package com.forsakenblank.omen.features.homes;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.movement.TeleportEffects;
import com.forsakenblank.omen.setting.DurationType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/** Players on their way home, and who fought a moment ago. Also remembers fights of players who left and came back. */
public final class HomeService {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	/** Less than this is not moving, such as settling on the ground. */
	private static final double TOLERANCE = 0.3;
	/** Blocks may touch the place a little, such as for someone who stood on a carpet. */
	private static final double EDGE = 1.0E-3;
	/** The longest time that the setting allows. */
	private static final long LONGEST_FIGHT = TimeUnit.HOURS.toMillis(1) / MILLISECONDS_PER_TICK;

	private final OmenServer omen;
	private final Map<UUID, Trip> trips = new HashMap<>();
	/** The tick of the last hit between players. */
	private final Map<UUID, Long> fights = new HashMap<>();

	private record Trip(Activation activation, Home home, ServerLevel from, Vec3 start, long arrives) {
	}

	public HomeService(OmenServer omen) {
		this.omen = omen;
		omen.scheduler.every((int) LONGEST_FIGHT, () -> this.fights.values().removeIf(tick -> tick + LONGEST_FIGHT < omen.scheduler.now()));
	}

	void go(Activation activation, Home home) throws RefusedException {
		ServerPlayer player = activation.player();
		this.requireReady(activation, home);
		long time = activation.setting(Features.HOMES.warmUp);

		if (time == 0) {
			this.trips.remove(player.getUUID());
			this.arrive(activation, home);
			return;
		}

		this.trips.put(player.getUUID(), new Trip(activation, home, player.level(), player.position(), this.omen.scheduler.now() + MovementService.ticks(time)));
		this.showTime(player, home, time);
	}

	/** Checked when it starts, and again when it is time to go. */
	private void requireReady(Activation activation, Home home) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		long wait = this.fightLeft(activation);

		if (wait > 0) {
			throw new RefusedException(Text.tr("home.fight", "You fought another player. Homes work again in %s.", DurationType.secondsLeft(wait)));
		}

		ServerLevel level = this.omen.server.getLevel(home.world());

		if (level == null) {
			throw new RefusedException(Text.tr("home.no_world", "The world of %s does not exist anymore.", home.name()));
		}

		requirePlace(this.omen, player, level, home.place(), Text.plain(home.name()));
	}

	/** The rules for where a teleport to a saved place may end: locked dimensions, arenas, the world border and blocks in the way. */
	public static void requirePlace(OmenServer omen, ServerPlayer player, ServerLevel level, Vec3 place, Component name) throws RefusedException {
		omen.dimensions.requireOpen(level.dimension(), player);
		omen.arenas.requireMove(player, level, place);

		// Blocks in places that are not loaded would not count.
		level.getChunkAt(BlockPos.containing(place));

		// Lying down is enough, because players do that by themselves where it is low.
		boolean free = level.getWorldBorder().isWithinBounds(place)
			&& level.noBlockCollision(null, player.getDimensions(Pose.SWIMMING).makeBoundingBox(place).deflate(EDGE));

		if (!free) {
			throw new RefusedException(Text.tr("home.blocked", "Something is in the way at %s, or it is outside of the world border.", name));
		}
	}

	/** In milliseconds. */
	private long fightLeft(Activation activation) {
		Long last = this.fights.get(activation.player().getUUID());
		return last == null ? 0 : Math.max(0, activation.setting(Features.HOMES.afterFight) - (this.omen.scheduler.now() - last) * MILLISECONDS_PER_TICK);
	}

	/** One player hit another. Counts for both. */
	public void fought(ServerPlayer attacker, ServerPlayer victim) {
		this.fights.put(attacker.getUUID(), this.omen.scheduler.now());
		this.fights.put(victim.getUUID(), this.omen.scheduler.now());
	}

	/** If someone hit another player, or was hit by one, in the last ticks. */
	public boolean foughtWithin(UUID player, int ticks) {
		Long last = this.fights.get(player);
		return last != null && this.omen.scheduler.now() - last < ticks;
	}

	public void hurt(ServerPlayer player) {
		Trip trip = this.trips.get(player.getUUID());

		if (trip != null && trip.activation.setting(Features.HOMES.stopsOnDamage)) {
			this.cancel(player, Text.tr("home.hurt", "You got hurt, so you are not going home."));
		}
	}

	/** Dying ends a fight, so that someone who lost everything can go home. */
	public void died(ServerPlayer player) {
		this.trips.remove(player.getUUID());
		this.fights.remove(player.getUUID());
	}

	public void left(UUID player) {
		this.trips.remove(player);
	}

	/** For bots, which never come back. */
	public void forget(UUID bot) {
		this.fights.remove(bot);
	}

	private void cancel(ServerPlayer player, Component reason) {
		this.trips.remove(player.getUUID());
		player.displayClientMessage(Text.bad(reason), true);
	}

	private void showTime(ServerPlayer player, Home home, long left) {
		player.displayClientMessage(this.stopsOnMoving(player)
			? Text.tr("home.going_still", "Going to %s in %s. Do not move.", home.name(), DurationType.secondsLeft(left))
			: Text.tr("home.going", "Going to %s in %s.", home.name(), DurationType.secondsLeft(left)), true);
	}

	private boolean stopsOnMoving(ServerPlayer player) {
		return this.omen.settings.get(Features.HOMES.stopsOnMoving, player.getUUID());
	}

	public void tick() {
		if (!this.trips.isEmpty()) {
			List.copyOf(this.trips.values()).forEach(this::tick);
		}
	}

	private void tick(Trip trip) {
		ServerPlayer player = trip.activation.player();
		UUID id = player.getUUID();

		// Someone who got a new body, for example by leaving the End, is somewhere else anyway.
		if (this.omen.server.getPlayerList().getPlayer(id) != player || !player.isAlive()) {
			this.trips.remove(id);
			return;
		}

		if (!this.omen.features.isStillAllowed(trip.activation)) {
			this.cancel(player, Text.tr("home.not_allowed", "You cannot use homes right now."));
			return;
		}

		if (player.level() != trip.from || this.stopsOnMoving(player) && player.position().distanceToSqr(trip.start) > TOLERANCE * TOLERANCE) {
			this.cancel(player, Text.tr("home.moved_away", "You moved, so you are not going home."));
			return;
		}

		long left = trip.arrives - this.omen.scheduler.now();

		if (left > 0) {
			if (left % TICKS_PER_SECOND == 0) {
				this.showTime(player, trip.home, left * MILLISECONDS_PER_TICK);
			}

			return;
		}

		this.trips.remove(id);

		try {
			this.requireReady(trip.activation, trip.home);
			this.arrive(trip.activation, trip.home);
		} catch (RefusedException e) {
			player.displayClientMessage(Text.bad(e.reason()), true);
		}
	}

	private void arrive(Activation activation, Home home) {
		ServerPlayer player = activation.player();
		ServerLevel level = this.omen.server.getLevel(home.world());
		ServerPlayer before = Quiet.enter(player);

		try {
			TeleportEffects.show(player, player.position());
			this.omen.movement.teleport(player, level, home.place(), home.yaw(), home.pitch());
			TeleportEffects.show(player, home.place());
		} finally {
			Quiet.leave(before);
		}

		player.displayClientMessage(Text.tr("home.arrived", "Welcome to %s.", home.name()), true);
	}
}
