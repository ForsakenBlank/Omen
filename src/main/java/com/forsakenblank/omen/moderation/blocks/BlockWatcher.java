package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.mixin.moderation.CompoundContainerAccessor;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.storage.BlockData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

import org.jspecify.annotations.Nullable;

/**
 * MOD-02: notices what players do to blocks and what is in them, for the {@link com.forsakenblank.omen.log.BlockLog}. Who
 * does something is known from {@link Quiet}, because every change happens while something of a player is worked on. Commands
 * are not in there on purpose, and neither is what happens by itself, such as water that flows.
 */
public final class BlockWatcher {
	/** How long the items that someone moves are added up, when they keep the screen open. */
	private static final int COLLECT_TICKS = 20 * 30;
	private static final int CHECK_EVERY = 20;
	/** How many shelves next to each other trade items at once. */
	private static final int SHELVES = 2;

	/** Who caused the explosion that is going on right now. */
	private static LifeEntry.@Nullable Person explosion;
	/** The block that a player places right now. */
	private static @Nullable BlockPos placing;
	/** Who lit TNT with a lever or something else that Minecraft does not remember. */
	private static final Map<Entity, LifeEntry.Person> LIT = new WeakHashMap<>();

	private final OmenServer omen;
	private final Map<UUID, Session> sessions = new HashMap<>();

	/** What someone moved since they opened a screen. Moving things around inside of a chest is nothing in the end. */
	private static final class Session {
		private final LifeEntry.Person who;
		private final AbstractContainerMenu menu;
		private final long started;
		private final Map<GlobalPos, List<Sum>> blocks = new LinkedHashMap<>();

		private Session(LifeEntry.Person who, AbstractContainerMenu menu, long started) {
			this.who = who;
			this.menu = menu;
			this.started = started;
		}
	}

	/** How many of one item went into a block. */
	private static final class Sum {
		private final ItemStack item;
		private int amount;
		private int slot;
		private long time;

		private Sum(ItemStack item) {
			this.item = item;
		}
	}

	public BlockWatcher(OmenServer omen) {
		this.omen = omen;
		omen.scheduler.every(CHECK_EVERY, this::check);
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof PrimedTnt tnt && tnt.getOwner() == null) {
				LifeEntry.Person who = explosion == null ? actor() : explosion;

				if (who != null) {
					LIT.put(tnt, who);
				}
			}
		});
	}

	// Who

	/** The player behind what happens right now, or null when it is nobody. */
	private static LifeEntry.@Nullable Person actor() {
		ServerPlayer player = Quiet.current();
		OmenServer omen = player == null || BotService.isBot(player) ? null : OmenServer.ifOnThread();
		return omen == null ? null : omen.identity.person(player);
	}

	/** An explosion starts. Gives what has to be handed to {@link #exploded}. */
	public static LifeEntry.@Nullable Person explode(ServerExplosion source) {
		LifeEntry.Person before = explosion;
		OmenServer omen = OmenServer.ifOnThread();

		if (omen != null) {
			explosion = causeOf(omen, source);
		}

		return before;
	}

	public static void exploded(LifeEntry.@Nullable Person before) {
		explosion = before;
	}

	/** Runs an explosion that was made by someone who is known already, also when they are offline by now. */
	public static void explodeFor(LifeEntry.Person who, Runnable action) {
		LifeEntry.Person before = explosion;
		explosion = who;

		try {
			action.run();
		} finally {
			explosion = before;
		}
	}

	private static LifeEntry.Person causeOf(OmenServer omen, ServerExplosion source) {
		if (source.getIndirectSourceEntity() instanceof ServerPlayer player && !BotService.isBot(player)) {
			return omen.identity.person(player);
		}

		ServerPlayer inside = PossessService.behind(source.getIndirectSourceEntity());

		if (inside == null) {
			inside = PossessService.behind(source.getDirectSourceEntity());
		}

		if (inside != null) {
			return omen.identity.person(inside);
		}

		Entity entity = source.getDirectSourceEntity();
		LifeEntry.Person lit = entity == null ? null : LIT.get(entity);

		if (lit != null) {
			return lit;
		}

		LifeEntry.Person now = source.getIndirectSourceEntity() == null ? actor() : null;

		if (now != null) {
			return now;
		}

		Entity maker = source.getIndirectSourceEntity() == null ? entity : source.getIndirectSourceEntity();
		return LifeEntry.Person.plain("", maker == null
			? Text.tr("blocklog.explosion", "An explosion").getString()
			: maker.getType().getDescription().getString());
	}

	// Blocks

	/** A player places a block here. Gives what was there before, to put back after it. */
	public static @Nullable BlockPos place(@Nullable BlockPos pos) {
		BlockPos before = placing;
		placing = pos;
		return before;
	}

	/** A block that is about to change, with what is lost when it does. */
	public record Pending(LifeEntry.Person who, BlockState before, @Nullable CompoundTag data) {
	}

	/** Gives null when nobody has to know about this change. Runs for every change of a block, so it has to be quick. */
	public static @Nullable Pending changing(LevelChunk chunk, BlockPos pos, BlockState after) {
		if (explosion == null && Quiet.current() == null) {
			return null;
		}

		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || !omen.settings.get(ModerationSettings.LOG_BLOCKS)) {
			return null;
		}

		BlockState before = chunk.getBlockState(pos);

		if (!matters(before, after, pos)) {
			return null;
		}

		LifeEntry.Person who = explosion == null ? actor() : explosion;

		if (who == null) {
			return null;
		}

		BlockEntity block = before.hasBlockEntity() && !before.is(after.getBlock()) ? chunk.getBlockEntity(pos) : null;
		return new Pending(who, before, block == null ? null : BlockData.of(block));
	}

	/** Doors that open and lamps that go on are still the same block. A second slab or candle is not. */
	private static boolean matters(BlockState before, BlockState after, BlockPos pos) {
		if (!before.is(after.getBlock())) {
			return true;
		}

		return before != after && (pos.equals(placing) || before.hasProperty(BlockStateProperties.WATERLOGGED)
			&& before.getValue(BlockStateProperties.WATERLOGGED) != after.getValue(BlockStateProperties.WATERLOGGED));
	}

	public static void changed(ServerLevel level, BlockPos pos, Pending pending, BlockState after) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen != null) {
			omen.blockLog.add(level.dimension(), new BlockEntry.Changed(System.currentTimeMillis(), pending.who, pos.immutable(), pending.before, after, pending.data));
		}
	}

	// What is in them

	/** One slot of a block, with what was in it. */
	private record Watched(BlockEntity block, int slot, ItemStack before, Slot source) {
	}

	/** Runs a click of a player in a screen, and notes what it moved into or out of blocks. */
	public static void click(AbstractContainerMenu menu, @Nullable ServerPlayer player, Runnable action) {
		OmenServer omen = player == null || BotService.isBot(player) ? null : OmenServer.ifOnThread();

		if (omen == null || !omen.settings.get(ModerationSettings.LOG_CONTAINERS)) {
			action.run();
			return;
		}

		List<Watched> watched = new ArrayList<>();

		for (Slot slot : menu.slots) {
			Container container = slot.container;
			int index = slot.getContainerSlot();

			if (container instanceof CompoundContainer both) {
				Container first = ((CompoundContainerAccessor) both).omen$getContainer1();
				boolean inFirst = index < first.getContainerSize();
				container = inFirst ? first : ((CompoundContainerAccessor) both).omen$getContainer2();
				index -= inFirst ? 0 : first.getContainerSize();
			}

			if (container instanceof BlockEntity block && block.getLevel() != null) {
				watched.add(new Watched(block, index, slot.getItem().copy(), slot));
			}
		}

		action.run();

		for (Watched slot : watched) {
			omen.blocks.compare(player, menu, slot.block, slot.slot, slot.before, slot.source.getItem());
		}
	}

	private void compare(ServerPlayer player, AbstractContainerMenu menu, BlockEntity block, int slot, ItemStack before, ItemStack after) {
		if (ItemStack.matches(before, after)) {
			return;
		}

		Session session = this.sessions.get(player.getUUID());

		if (session != null && session.menu != menu) {
			this.finish(session);
			session = null;
		}

		if (session == null) {
			session = new Session(this.omen.identity.person(player), menu, this.omen.scheduler.now());
			this.sessions.put(player.getUUID(), session);
		}

		GlobalPos place = GlobalPos.of(block.getLevel().dimension(), block.getBlockPos().immutable());
		List<Sum> sums = session.blocks.computeIfAbsent(place, any -> new ArrayList<>());
		add(sums, before, -before.getCount(), slot);
		add(sums, after, after.getCount(), slot);
	}

	private static void add(List<Sum> sums, ItemStack stack, int amount, int slot) {
		if (stack.isEmpty()) {
			return;
		}

		Sum sum = null;

		for (Sum other : sums) {
			if (ItemStack.isSameItemSameComponents(other.item, stack)) {
				sum = other;
			}
		}

		if (sum == null) {
			sum = new Sum(stack.copyWithCount(1));
			sums.add(sum);
		}

		sum.amount += amount;
		sum.time = System.currentTimeMillis();

		if (amount < 0) {
			sum.slot = slot;
		}
	}

	private void check() {
		for (Iterator<Map.Entry<UUID, Session>> all = this.sessions.entrySet().iterator(); all.hasNext(); ) {
			Map.Entry<UUID, Session> entry = all.next();
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(entry.getKey());
			Session session = entry.getValue();

			if (player == null || player.containerMenu != session.menu || this.omen.scheduler.now() - session.started > COLLECT_TICKS) {
				this.finish(session);
				all.remove();
			}
		}
	}

	private void finish(Session session) {
		session.blocks.forEach((place, sums) -> {
			for (Sum sum : sums) {
				if (sum.amount != 0) {
					this.omen.blockLog.add(place.dimension(), new BlockEntry.Moved(sum.time, session.who, place.pos(), sum.item, sum.amount, sum.slot));
				}
			}
		});
	}

	/** Hands everything that was added up to the log, for example before someone reads it. */
	public void flush() {
		this.sessions.values().forEach(this::finish);
		this.sessions.clear();
	}

	// Blocks that hold items without a screen

	/** What is in the blocks that a click on this one can change, such as a jukebox or a bookshelf. */
	public static @Nullable List<Contents> beforeUse(ServerPlayer player, ServerLevel level, BlockPos pos) {
		OmenServer omen = BotService.isBot(player) ? null : OmenServer.ifOnThread();

		if (omen == null || !omen.settings.get(ModerationSettings.LOG_CONTAINERS)) {
			return null;
		}

		List<Contents> found = new ArrayList<>();
		BlockState state = level.getBlockState(pos);

		if (state.getBlock() instanceof ShelfBlock) {
			Direction side = state.getValue(ShelfBlock.FACING).getClockWise();

			for (int step = -SHELVES; step <= SHELVES; step++) {
				if (level.getBlockEntity(pos.relative(side, step)) instanceof ShelfBlockEntity shelf) {
					found.add(Contents.of(shelf, shelf));
				}
			}
		} else if (level.getBlockEntity(pos) instanceof BlockEntity block && block instanceof Container container
			// Looking into a chest that nobody opened yet would fill it.
			&& !(block instanceof RandomizableContainer chest && chest.getLootTable() != null)) {
			found.add(Contents.of(block, container));
		}

		return found.isEmpty() ? null : found;
	}

	public static void afterUse(ServerPlayer player, List<Contents> before) {
		OmenServer omen = OmenServer.ifOnThread();

		for (Contents contents : before) {
			// What was in a block that is gone is in the entry about the block.
			if (omen != null && !contents.block.isRemoved()) {
				for (int slot = 0; slot < contents.items.size(); slot++) {
					omen.blocks.compare(player, player.containerMenu, contents.block, slot, contents.items.get(slot), contents.container.getItem(slot));
				}
			}
		}
	}

	/** A block with copies of everything in it. */
	public record Contents(BlockEntity block, Container container, List<ItemStack> items) {
		private static Contents of(BlockEntity block, Container container) {
			List<ItemStack> items = new ArrayList<>();

			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				items.add(container.getItem(slot).copy());
			}

			return new Contents(block, container, items);
		}
	}
}
