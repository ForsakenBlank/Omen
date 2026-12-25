package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Moment;
import com.forsakenblank.omen.setting.MomentType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingScope;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;

import org.jspecify.annotations.Nullable;

/** RUL-09: keeps everyone out of the Nether or the End until an admin opens it, or until a date. */
public final class DimensionLocks {
	private static final int CHECK_INTERVAL = 10;
	/** When the countdown says something, in seconds before it opens. */
	private static final long[] MARKS = {
		7 * 86400, 3 * 86400, 2 * 86400, 86400, 12 * 3600, 6 * 3600, 3 * 3600, 3600, 1800, 600, 300, 60, 30, 10, 5, 4, 3, 2, 1
	};

	private final OmenServer omen;
	private final List<Lock> locks = List.of(
		new Lock(Level.NETHER, RuleSettings.NETHER_LOCKED, RuleSettings.NETHER_OPENS, Text.tr("dimension.nether", "The Nether")),
		new Lock(Level.END, RuleSettings.END_LOCKED, RuleSettings.END_OPENS, Text.tr("dimension.end", "The End")));

	private static final class Lock {
		private final ResourceKey<Level> world;
		private final Setting<Boolean> locked;
		private final Setting<Moment> opens;
		private final Component name;
		/** What everyone was told last. */
		private boolean wasLocked;
		private Moment wasOpening = Moment.NONE;
		/** The seconds that were left when it was last looked at. */
		private long left = Long.MAX_VALUE;

		private Lock(ResourceKey<Level> world, Setting<Boolean> locked, Setting<Moment> opens, Component name) {
			this.world = world;
			this.locked = locked;
			this.opens = opens;
			this.name = name;
		}
	}

	public DimensionLocks(OmenServer omen) {
		this.omen = omen;

		for (Lock lock : this.locks) {
			lock.wasLocked = omen.settings.get(lock.locked);
			lock.wasOpening = omen.settings.get(lock.opens);
			lock.left = secondsLeft(lock.wasOpening);
		}

		omen.scheduler.every(CHECK_INTERVAL, this::check);
	}

	/** Rounded up. A date that has passed is 0, and no date is the highest number. */
	private static long secondsLeft(Moment moment) {
		return moment.time() == null ? Long.MAX_VALUE : Math.max(0, Math.ceilDiv(Duration.between(LocalDateTime.now(), moment.time()).toMillis(), 1000L));
	}

	private @Nullable Lock lock(ResourceKey<Level> world) {
		for (Lock lock : this.locks) {
			if (lock.world == world) {
				return lock;
			}
		}

		return null;
	}

	private boolean isLocked(Lock lock) {
		return this.omen.settings.get(lock.locked) && secondsLeft(this.omen.settings.get(lock.opens)) > 0;
	}

	private boolean isFree(ServerPlayer player) {
		return this.omen.settings.get(RuleSettings.ENTER_LOCKED, player.getUUID());
	}

	/** If this world is closed for this player. */
	public boolean isClosed(ResourceKey<Level> world, ServerPlayer player) {
		Lock lock = this.lock(world);
		return lock != null && this.isLocked(lock) && !this.isFree(player);
	}

	public void requireOpen(ResourceKey<Level> world, ServerPlayer player) throws RefusedException {
		if (this.isClosed(world, player)) {
			throw new RefusedException(this.closedText(this.lock(world)));
		}
	}

	private Component closedText(Lock lock) {
		Moment opens = this.omen.settings.get(lock.opens);
		return opens.time() == null
			? Text.tr("dimension.closed", "%s is locked.", lock.name)
			: Text.tr("dimension.closed_until", "%s is locked. It opens in %s.", lock.name, timeText(secondsLeft(opens)));
	}

	private static String timeText(long seconds) {
		// Seconds do not matter when it still takes hours.
		long shown = seconds >= 3600 ? seconds - seconds % 60 : seconds;
		return DurationType.text(TimeUnit.SECONDS.toMillis(shown));
	}

	/** Something stands in a portal. With players on it, all of them have to be allowed. Without, nothing gets through. */
	public static boolean keepsOut(Entity entity, ResourceKey<Level> world) {
		OmenServer omen = OmenServer.ifOnThread();
		Lock lock = omen == null || entity.level().dimension() == world ? null : omen.dimensions.lock(world);

		if (lock == null || !omen.dimensions.isLocked(lock)) {
			return false;
		}

		List<ServerPlayer> players = entity.getSelfAndPassengers().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).toList();

		if (!players.isEmpty() && players.stream().allMatch(omen.dimensions::isFree)) {
			return false;
		}

		players.forEach(player -> player.displayClientMessage(Text.bad(omen.dimensions.closedText(lock)), true));
		return true;
	}

	/** Dying must not bring anyone back into a locked dimension. */
	public static TeleportTransition respawn(ServerPlayer player, TeleportTransition wanted) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen != null && omen.dimensions.isClosed(wanted.newLevel().dimension(), player)
			? TeleportTransition.createDefault(player, wanted.postTeleportTransition())
			: wanted;
	}

	private void check() {
		for (Lock lock : this.locks) {
			this.check(lock);
		}

		if (this.omen.settings.get(RuleSettings.SEND_OUT)) {
			for (ServerPlayer player : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
				// Whoever watches someone is not really there.
				if (player.isAlive() && !SpectateService.isWatching(player) && this.isClosed(player.level().dimension(), player)) {
					this.sendOut(player);
				}
			}
		}
	}

	private void sendOut(ServerPlayer player) {
		Component reason = this.closedText(this.lock(player.level().dimension()));
		player.stopRiding();

		if (player.isSleeping()) {
			player.stopSleepInBed(true, true);
		}

		TeleportTransition way = player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
		this.omen.movement.teleport(player, way.newLevel(), way.position(), way.yRot(), way.xRot());
		player.sendSystemMessage(Text.bad(reason));
	}

	private void check(Lock lock) {
		boolean locked = this.omen.settings.get(lock.locked);
		Moment opens = this.omen.settings.get(lock.opens);
		long before = lock.left;
		long left = secondsLeft(opens);
		lock.left = left;

		if (left == 0) {
			this.dateCame(lock, locked);
			return;
		}

		if (locked != lock.wasLocked || locked && !opens.equals(lock.wasOpening)) {
			lock.wasLocked = locked;
			lock.wasOpening = opens;
			this.announce(locked
				? opens.time() == null
					? Text.tr("dimension.now_locked", "%s is locked now.", lock.name)
					: Text.tr("dimension.now_locked_until", "%s is locked now. It opens on %s, in %s.", lock.name, MomentType.INSTANCE.format(opens), timeText(left))
				: Text.tr("dimension.now_open", "%s is open now!", lock.name), !locked);
			return;
		}

		lock.wasOpening = opens;

		if (!locked) {
			return;
		}

		// Only the last one, when several went by at once.
		long passed = 0;

		for (long mark : MARKS) {
			if (before > mark && left <= mark) {
				passed = mark;
			}
		}

		if (passed > 0) {
			this.announce(Text.tr("dimension.opens_in", "%s opens in %s.", lock.name, timeText(passed)), false);
		}
	}

	/** The date has come. The settings are cleared, so that they show how it is and an old date does not open the next lock. */
	private void dateCame(Lock lock, boolean locked) {
		lock.wasLocked = false;
		lock.wasOpening = Moment.NONE;
		lock.left = Long.MAX_VALUE;

		try {
			this.omen.settings.reset(Actor.OMEN, List.of(lock.locked, lock.opens), SettingScope.SERVER);
		} catch (RefusedException e) {
			throw new IllegalStateException("Omen itself can change everything", e);
		}

		if (locked) {
			this.announce(Text.tr("dimension.now_open", "%s is open now!", lock.name), true);
		}
	}

	private void announce(MutableComponent text, boolean opens) {
		if (this.omen.settings.get(RuleSettings.ANNOUNCE_DIMENSIONS)) {
			Announcements.send(this.omen, text.withStyle(opens ? ChatFormatting.GREEN : ChatFormatting.GOLD),
				opens ? SoundEvents.PORTAL_TRAVEL : SoundEvents.NOTE_BLOCK_BELL.value(), opens ? 0.3F : 1);
		}
	}
}
