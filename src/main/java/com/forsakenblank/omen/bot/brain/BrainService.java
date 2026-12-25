package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.movement.TeleportEffects;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** What the brains of all bots share: the search for paths, the groups that fight together, and how often they can think. */
public final class BrainService {
	private static final double NANOSECONDS_PER_MILLISECOND = 1.0E6;
	private static final int GROUP_EVERY = 10;
	private static final int MEASURE_EVERY = 20;
	/** A tick that takes longer than this is late, in milliseconds. Bots make room before that. */
	private static final double BUSY = 40;
	private static final double LATE = 50;
	private static final double VERY_LATE = 80;
	/** How many places it looks at until it gives up. */
	private static final int PLACES = 24;

	private final OmenServer omen;
	final Paths paths = new Paths();
	private final Set<Brain> brains = new LinkedHashSet<>();
	private final Map<Object, Squad> squads = new HashMap<>();
	/** 1 when the server keeps up, and more when bots have to think less often. */
	private int slowness = 1;

	public BrainService(OmenServer omen) {
		this.omen = omen;
	}

	/** Gives a bot a brain. Call {@link Brain#tick} for it, and {@link #remove} before the bot goes away. */
	public Brain add(Bot bot, Cause cause, Skill skill, Set<Trick> tricks) {
		Squad squad = this.squads.computeIfAbsent(cause.side(), side -> new Squad());
		Brain brain = new Brain(this, bot, cause, skill, Set.copyOf(tricks), squad);
		squad.add(brain);
		this.brains.add(brain);
		return brain;
	}

	public void remove(Brain brain) {
		this.brains.remove(brain);
		this.paths.forget(brain);
		brain.squad().remove(brain);
		this.squads.values().removeIf(Squad::isEmpty);
	}

	long now() {
		return this.omen.scheduler.now();
	}

	/** How long to wait until the next thought. */
	int pause(int ticks) {
		return ticks * this.slowness;
	}

	/** Comes before the bots do something. */
	public void tick() {
		if (this.brains.isEmpty()) {
			return;
		}

		if (this.now() % MEASURE_EVERY == 0) {
			double time = this.omen.server.getAverageTickTimeNanos() / NANOSECONDS_PER_MILLISECOND;
			this.slowness = time > VERY_LATE ? 4 : time > LATE ? 3 : time > BUSY ? 2 : 1;
		}

		if (this.now() % this.pause(GROUP_EVERY) == 0) {
			this.group();
			this.squads.values().forEach(Squad::think);
		}

		this.paths.tick();
	}

	/** Bots can change sides at any time. */
	private void group() {
		for (Brain brain : this.brains) {
			Squad now = this.squads.computeIfAbsent(brain.cause.side(), side -> new Squad());

			if (now != brain.squad()) {
				brain.squad().remove(brain);
				now.add(brain);
				brain.setSquad(now);
			}
		}

		this.squads.values().removeIf(Squad::isEmpty);
	}

	/**
	 * Finds a place for someone near another place, that can be seen from there.
	 *
	 * @return null when there is none
	 */
	public static @Nullable Vec3 findPlace(ServerLevel level, Vec3 centre, double nearest, double furthest) {
		RandomSource random = level.getRandom();
		Vec3 eyes = centre.add(0, 1.5, 0);

		for (int tries = 0; tries < PLACES; tries++) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			double distance = nearest + random.nextDouble() * (furthest - nearest);
			Vec3 found = Ground.find(level, centre.x + Math.cos(angle) * distance, centre.y, centre.z + Math.sin(angle) * distance, 2, 4, true);

			if (found != null && Ground.isVisible(level, eyes, found.add(0, 1, 0))) {
				return found;
			}
		}

		return null;
	}

	void teleport(ServerPlayer body, ServerLevel level, Vec3 place) {
		TeleportEffects.show(body, body.position());
		body.stopUsingItem();
		body.stopRiding();
		body.teleportTo(level, place.x, place.y, place.z, Set.of(), body.getYRot(), 0, true);
		body.setDeltaMovement(Vec3.ZERO);
		body.resetFallDistance();
		TeleportEffects.show(body, place);
	}

	/** The world closes. */
	public void close() {
		new HashSet<>(this.brains).forEach(this::remove);
		this.paths.clear();
	}
}
