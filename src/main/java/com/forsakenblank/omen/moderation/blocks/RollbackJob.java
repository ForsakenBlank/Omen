package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.log.LifeEntry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.TagValueInput;

import org.jspecify.annotations.Nullable;

/**
 * Changes many blocks and items, a few in every tick. Blocks are changed without telling the ones next to them, because
 * otherwise torches and doors would fall off while only half of the wall is back. Fences and the like are put right at the
 * end.
 */
final class RollbackJob {
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** The rest waits for the next tick when it takes longer than this, in nanoseconds. */
	private static final long LONGEST = 8_000_000;
	/** A chunk that is not there after this many ticks is left out. */
	private static final int LONGEST_WAIT = 20 * 30;

	private final OmenServer omen;
	private final ServerLevel level;
	private final List<Step> steps = new ArrayList<>();
	/** What was really done, for undoing it. */
	private final RollbackResult result = new RollbackResult();
	/** Makes the entry for the log about a place. The second value is true when it is about items. */
	private final BiFunction<BlockPos, Boolean, BlockEntry> note;
	private final Set<BlockPos> notedItems = new HashSet<>();
	private int next;
	private int waited;
	private int changedItems;
	private int failed;

	private sealed interface Step {
		BlockPos pos();
	}

	/** @param expected only when this is there now, or null when that does not matter */
	private record SetBlock(BlockPos pos, BlockState goal, @Nullable CompoundTag data, @Nullable BlockState expected) implements Step {
	}

	private record MoveItems(BlockPos pos, ItemStack item, int amount, int slot) implements Step {
	}

	/** Lets a block and the ones around it fit together again. */
	private record Settle(BlockPos pos) implements Step {
	}

	private RollbackJob(OmenServer omen, ServerLevel level, BiFunction<BlockPos, Boolean, BlockEntry> note) {
		this.omen = omen;
		this.level = level;
		this.note = note;
	}

	static RollbackJob of(OmenServer omen, ServerLevel level, RollbackPlan plan, String id, LifeEntry.Person by) {
		RollbackJob job = new RollbackJob(omen, level, (pos, items) -> new BlockEntry.RolledBack(System.currentTimeMillis(), by, pos, id, plan.target(), plan.area().since(), items));
		plan.blocks().forEach(block -> job.steps.add(new SetBlock(block.pos(), block.goal(), block.data(), null)));
		plan.items().forEach(items -> job.steps.add(new MoveItems(items.pos(), items.item(), items.amount(), items.slot())));
		plan.blocks().forEach(block -> job.steps.add(new Settle(block.pos())));
		return job;
	}

	/** The way back. What changed since the rollback stays as it is. */
	static RollbackJob undo(OmenServer omen, ServerLevel level, RollbackResult done, String id, LifeEntry.Person by, LifeEntry.Person target) {
		RollbackJob job = new RollbackJob(omen, level, (pos, items) -> new BlockEntry.Restored(System.currentTimeMillis(), by, pos, id, target, items));
		done.items().reversed().forEach(items -> job.steps.add(new MoveItems(items.pos(), items.item(), -items.amount(), items.slot())));
		done.blocks().reversed().forEach(block -> job.steps.add(new SetBlock(block.pos(), block.before(), block.data(), block.set())));
		done.blocks().forEach(block -> job.steps.add(new Settle(block.pos())));
		return job;
	}

	int done() {
		return this.next;
	}

	int total() {
		return this.steps.size();
	}

	RollbackResult result() {
		return this.result;
	}

	/** How many items were moved. */
	int changedItems() {
		return this.changedItems;
	}

	/** How many changes were not possible, for example because the chest is gone or full. */
	int failed() {
		return this.failed;
	}

	/** Gives true when everything is done. */
	boolean tick(int most) {
		long end = System.nanoTime() + LONGEST;

		for (int i = 0; i < most && this.next < this.steps.size() && System.nanoTime() < end; i++) {
			Step step = this.steps.get(this.next);

			if (!this.isLoaded(step.pos())) {
				if (++this.waited < LONGEST_WAIT) {
					return false;
				}

				this.failed++;
			} else {
				this.waited = 0;

				try {
					this.run(step);
				} catch (RuntimeException e) {
					Omen.LOGGER.error("A rollback could not change {}", step.pos().toShortString(), e);
					this.failed++;
				}
			}

			this.next++;
		}

		return this.next >= this.steps.size();
	}

	/** Asks for the chunk without waiting for it. */
	private boolean isLoaded(BlockPos pos) {
		ChunkPos chunk = new ChunkPos(pos);

		if (this.level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null) {
			return true;
		}

		this.level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, chunk, 0);
		return false;
	}

	private void run(Step step) {
		switch (step) {
			case SetBlock block -> this.set(block);
			case MoveItems items -> this.move(items);
			case Settle settle -> this.settle(settle.pos);
		}
	}

	private void set(SetBlock step) {
		BlockPos pos = step.pos;
		BlockState now = this.level.getBlockState(pos);

		if (step.expected != null && !now.is(step.expected.getBlock())) {
			this.failed++;
			return;
		}

		if (now == step.goal && step.data == null) {
			return;
		}

		BlockEntity old = this.level.getBlockEntity(pos);
		CompoundTag lost = old == null ? null : BlockWatcher.dataOf(old, this.omen);
		this.level.setBlock(pos, step.goal, QUIETLY);
		BlockEntity made = step.data == null ? null : this.level.getBlockEntity(pos);

		if (made != null) {
			try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(made.problemPath(), Omen.LOGGER)) {
				made.loadWithComponents(TagValueInput.create(problems, this.level.registryAccess(), step.data.copy()));
			}

			made.setChanged();
			this.level.sendBlockUpdated(pos, step.goal, step.goal, Block.UPDATE_CLIENTS);
		}

		this.result.blocks().add(new RollbackResult.Block(pos, now, lost, step.goal));
		this.omen.blockLog.add(this.level.dimension(), this.note.apply(pos, false));
	}

	private void move(MoveItems step) {
		if (!(this.level.getBlockEntity(step.pos) instanceof Container container)) {
			this.failed++;
			return;
		}

		int wanted = Math.abs(step.amount);
		int done = step.amount > 0 ? putIn(container, step.item, wanted, step.slot) : takeOut(container, step.item, wanted);

		if (done < wanted) {
			this.failed++;
		}

		if (done == 0) {
			return;
		}

		container.setChanged();
		this.changedItems += done;
		this.result.items().add(new RollbackResult.Items(step.pos, step.item, step.amount > 0 ? done : -done, step.slot));

		if (this.notedItems.add(step.pos)) {
			this.omen.blockLog.add(this.level.dimension(), this.note.apply(step.pos, true));
		}
	}

	/** First where they were, then with others of the same kind, and then anywhere. */
	private static int putIn(Container container, ItemStack item, int amount, int first) {
		int left = amount;

		if (first >= 0 && first < container.getContainerSize()) {
			left -= putIn(container, item, left, first, true);
		}

		for (int slot = 0; slot < container.getContainerSize() && left > 0; slot++) {
			left -= putIn(container, item, left, slot, false);
		}

		for (int slot = 0; slot < container.getContainerSize() && left > 0; slot++) {
			left -= container.canPlaceItem(slot, item) ? putIn(container, item, left, slot, true) : 0;
		}

		return amount - left;
	}

	private static int putIn(Container container, ItemStack item, int amount, int slot, boolean empty) {
		ItemStack there = container.getItem(slot);

		if (there.isEmpty() ? !empty : !ItemStack.isSameItemSameComponents(there, item)) {
			return 0;
		}

		int fits = Math.min(amount, container.getMaxStackSize(item) - there.getCount());

		if (fits <= 0) {
			return 0;
		}

		container.setItem(slot, item.copyWithCount(there.getCount() + fits));
		return fits;
	}

	private static int takeOut(Container container, ItemStack item, int amount) {
		int left = amount;

		for (int slot = container.getContainerSize() - 1; slot >= 0 && left > 0; slot--) {
			ItemStack there = container.getItem(slot);

			if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, item)) {
				int taken = Math.min(left, there.getCount());
				container.setItem(slot, taken == there.getCount() ? ItemStack.EMPTY : there.copyWithCount(there.getCount() - taken));
				left -= taken;
			}
		}

		return amount - left;
	}

	private void settle(BlockPos pos) {
		this.settleOne(pos);

		for (Direction direction : Direction.values()) {
			BlockPos beside = pos.relative(direction);

			if (this.level.getChunkSource().getChunkNow(beside.getX() >> 4, beside.getZ() >> 4) != null) {
				this.settleOne(beside);
			}
		}
	}

	private void settleOne(BlockPos pos) {
		if (this.level.isOutsideBuildHeight(pos)) {
			return;
		}

		BlockState state = this.level.getBlockState(pos);
		BlockState fitting = Block.updateFromNeighbourShapes(state, this.level, pos);

		// Something that cannot stay there would become another block. That is not for a rollback to decide.
		if (fitting != state && fitting.is(state.getBlock())) {
			this.level.setBlock(pos, fitting, QUIETLY);
		}

		FluidState fluid = this.level.getFluidState(pos);

		if (!fluid.isEmpty()) {
			this.level.scheduleTick(pos, fluid.getType(), fluid.getType().getTickDelay(this.level));
		}
	}

	/** The server stops. What was not done yet stays as it is. */
	void stop() {
		this.next = this.steps.size();
	}
}
