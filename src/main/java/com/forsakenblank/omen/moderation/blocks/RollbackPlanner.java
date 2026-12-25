package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.log.BlockLog;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.LogArea;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * Reads the log backwards, and works out how every place was before one player changed it. What others did after that
 * stays. Runs on the thread of the log.
 */
final class RollbackPlanner implements BlockLog.Reader {
	private final LifeEntry.Person target;
	private final Map<BlockPos, Place> places = new HashMap<>();

	RollbackPlanner(LifeEntry.Person target) {
		this.target = target;
	}

	private static final class Place {
		/** How it was before, or null when this player did not change the block last. */
		private @Nullable BlockState goal;
		private @Nullable CompoundTag data;
		private @Nullable BlockState last;
		/** Someone else did something here. Everything before that stays as it is. */
		private boolean closed;
		private boolean skipped;
		private final List<Sum> items = new ArrayList<>();
		private final List<Rolled> rolled = new ArrayList<>();
		/** Rollbacks that were undone here. */
		private final List<BlockEntry.Restored> restored = new ArrayList<>();
	}

	private static final class Sum {
		private final ItemStack item;
		private int amount;
		private int slot;

		private Sum(ItemStack item) {
			this.item = item;
		}
	}

	/** Everything that a player did here since a moment was rolled back already. */
	private record Rolled(String player, long since, boolean items) {
	}

	@Override
	public boolean next(BlockEntry entry) {
		Place place = this.places.computeIfAbsent(entry.pos(), any -> new Place());

		switch (entry) {
			case BlockEntry.Restored restored -> place.restored.add(restored);
			case BlockEntry.RolledBack rolled -> {
				if (place.restored.stream().noneMatch(restored -> restored.id().equals(rolled.id()) && restored.items() == rolled.items())) {
					place.rolled.add(new Rolled(rolled.of().uuid(), rolled.since(), rolled.items()));
				}
			}
			case BlockEntry.Changed changed -> {
				if (!isRolledBack(place, entry, false)) {
					this.block(place, changed);
				}
			}
			case BlockEntry.Moved moved -> {
				if (!isRolledBack(place, entry, true)) {
					this.items(place, moved);
				}
			}
		}

		return true;
	}

	private static boolean isRolledBack(Place place, BlockEntry entry, boolean items) {
		return !entry.who().uuid().isEmpty()
			&& place.rolled.stream().anyMatch(rolled -> rolled.items == items && rolled.player.equals(entry.who().uuid()) && entry.time() >= rolled.since);
	}

	private boolean isTarget(BlockEntry entry) {
		return entry.who().uuid().equals(this.target.uuid());
	}

	private void block(Place place, BlockEntry.Changed changed) {
		if (!this.isTarget(changed)) {
			place.closed = true;
		} else if (place.closed) {
			place.skipped |= place.goal == null;
		} else {
			if (place.last == null) {
				place.last = changed.after();
			}

			place.goal = changed.before();
			place.data = changed.data();
		}
	}

	private void items(Place place, BlockEntry.Moved moved) {
		if (!this.isTarget(moved)) {
			// A chest that others used stays, whoever placed it.
			place.closed = true;
			return;
		}

		Sum sum = null;

		for (Sum other : place.items) {
			if (ItemStack.isSameItemSameComponents(other.item, moved.item())) {
				sum = other;
			}
		}

		if (sum == null) {
			sum = new Sum(moved.item());
			place.items.add(sum);
		}

		sum.amount -= moved.amount();

		if (moved.amount() < 0) {
			sum.slot = moved.slot();
		}
	}

	/** Everything of one chunk together, from the bottom to the top. */
	private static final Comparator<BlockPos> ORDER = Comparator
		.comparingLong((BlockPos pos) -> ChunkPos.asLong(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())))
		.thenComparingInt(BlockPos::getY)
		.thenComparingInt(BlockPos::getX)
		.thenComparingInt(BlockPos::getZ);

	RollbackPlan plan(LogArea area, BlockPos middle, int radius, long time) {
		List<RollbackPlan.Block> blocks = new ArrayList<>();
		List<RollbackPlan.Items> items = new ArrayList<>();
		int skipped = 0;

		for (Map.Entry<BlockPos, Place> entry : this.places.entrySet()) {
			BlockPos pos = entry.getKey();
			Place place = entry.getValue();
			skipped += place.skipped ? 1 : 0;

			if (place.goal != null && (place.goal != place.last || place.data != null)) {
				blocks.add(new RollbackPlan.Block(pos, place.goal, place.data));
			}

			// What they put in a block that they placed goes away together with it.
			boolean leaves = place.goal != null && !place.goal.hasBlockEntity();

			for (Sum sum : place.items) {
				if (sum.amount != 0 && !leaves) {
					items.add(new RollbackPlan.Items(pos, sum.item, sum.amount, sum.slot));
				}
			}
		}

		blocks.sort(Comparator.comparing(RollbackPlan.Block::pos, ORDER));
		items.sort(Comparator.comparing(RollbackPlan.Items::pos, ORDER));
		return new RollbackPlan(this.target, area, middle, radius, time, blocks, items, skipped);
	}
}
