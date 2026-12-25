package com.forsakenblank.omen.features.magnet;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.mixin.magnet.ItemEntityAccessor;
import com.forsakenblank.omen.rules.ItemLimits;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pulls drops and XP to the player. One use goes on for as long as there is something to pull. */
public final class ItemMagnet extends Trait {
	private static final int MILLISECONDS_PER_TICK = 50;
	/** How often it pulls, in ticks. Things keep their speed in between. */
	private static final int INTERVAL = 2;
	/** How long nothing has to be pulled until a use is over, in ticks. */
	private static final int REST = 20;
	/** How long to wait after a cooldown or cost got in the way, in ticks. */
	private static final int RETRY = 20;
	/** How many things move at the same time. Keeps huge piles from slowing down the server. */
	private static final int MOST = 128;
	private static final int MAX_IGNORED = 256;
	/** Blocks per tick. */
	private static final double SPEED = 0.45;
	/** From here on, picking up works by itself. */
	private static final double CLOSE = 0.5;
	private static final double HOP = 0.25;

	private final List<Setting<Integer>> ranges = List.of(this.range(1, 4), this.range(2, 8), this.range(3, 16));
	private final Setting<List<Item>> ignored = this.setting(Setting.of("ignored", ListType.items(MAX_IGNORED), List.<Item>of())
		.name("Ignored items")
		.describe("These items are left where they are."));
	private final Setting<Long> wait = this.setting(Setting.of("wait", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(2))
		.name("Wait for thrown items")
		.describe("How long an item that another player threw is left alone, so that they can give it to someone else."));

	private final Map<UUID, Pull> pulls = new HashMap<>();

	/** What the magnet of a player is doing. Times are ticks of the scheduler. */
	private static final class Pull {
		private long lastFound;
		private long retryAt;
	}

	public ItemMagnet() {
		super(FeatureInfo.of("item_magnet", "Item Magnet", Items.LODESTONE)
			.describe("Pulls drops and XP to you. Higher levels reach further.")
			.levels(3, 3), true);
	}

	private Setting<Integer> range(int level, int blocks) {
		return this.setting(Setting.of("range_" + level, new WholeType(1, 32), blocks)
			.name("Range at level " + level)
			.describe("How many blocks away things are pulled from."));
	}

	@Override
	protected void tick(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();
		long now = omen == null ? 1 : omen.scheduler.now();

		if (omen == null || now % INTERVAL != 0) {
			return;
		}

		Pull pull = this.pulls.computeIfAbsent(player.getUUID(), id -> new Pull());
		List<Entity> found = now < pull.retryAt ? List.of() : this.find(omen, player, level);

		if (found.isEmpty()) {
			if (now - pull.lastFound >= REST) {
				omen.features.finish(player, this);
			}

			return;
		}

		if (!omen.features.isInUse(player, this) && !omen.features.tryTrigger(player, this)) {
			pull.retryAt = now + RETRY;
			return;
		}

		pull.lastFound = now;
		Vec3 goal = player.position().add(0, player.getBbHeight() / 2, 0);
		found.stream().limit(MOST).forEach(thing -> pull(thing, goal));
	}

	private List<Entity> find(OmenServer omen, ServerPlayer player, int level) {
		// Things that fly to someone hidden would show where they are.
		if (!player.isAlive() || player.isSpectator() || IdentityService.isHidden(player) || LivesService.isGhost(player)) {
			return List.of();
		}

		UUID id = player.getUUID();
		int range = omen.settings.get(this.ranges.get(level - 1), id);
		List<Item> never = omen.settings.get(this.ignored, id);
		long waitTicks = omen.settings.get(this.wait, id) / MILLISECONDS_PER_TICK;
		AABB area = player.getBoundingBox().inflate(range);
		Predicate<Entity> inReach = thing -> thing.isAlive() && thing.closerThan(player, range) && !thing.closerThan(player, CLOSE);
		return player.level().getEntities(player, area, inReach.and(thing -> switch (thing) {
			case ItemEntity item -> !never.contains(item.getItem().getItem()) && mayTake(player, item, waitTicks) && hasRoom(player, item.getItem());
			case ExperienceOrb orb -> true;
			default -> false;
		}));
	}

	/** Only what the player could pick up. Items that someone just threw may be for someone else. */
	private static boolean mayTake(ServerPlayer player, ItemEntity item, long waitTicks) {
		ItemEntityAccessor access = (ItemEntityAccessor) item;
		UUID target = access.omen$getTarget();
		EntityReference<Entity> thrower = access.omen$getThrower();
		return !item.hasPickUpDelay()
			&& (target == null || target.equals(player.getUUID()))
			&& (thrower == null || thrower.getUUID().equals(player.getUUID()) || item.tickCount >= waitTicks);
	}

	private static boolean hasRoom(ServerPlayer player, ItemStack stack) {
		Inventory inventory = player.getInventory();
		return player.hasInfiniteMaterials()
			|| (inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0) && ItemLimits.hasRoom(player, stack);
	}

	private static void pull(Entity thing, Vec3 goal) {
		Vec3 way = goal.subtract(thing.position());
		Vec3 speed = way.normalize().scale(Math.min(SPEED, way.length() / INTERVAL));

		// Hops over the edge of a block that is in the way.
		if (thing.horizontalCollision) {
			speed = new Vec3(speed.x, Math.max(speed.y, HOP), speed.z);
		}

		thing.setDeltaMovement(speed);
		thing.needsSync = true;
	}

	@Override
	protected void remove(ServerPlayer player) {
		this.pulls.remove(player.getUUID());
	}

	@Override
	protected void forget(UUID player) {
		this.pulls.remove(player);
	}
}
