package com.forsakenblank.omen.bot.brain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;

/**
 * All bots on the same side. Spreads them around whoever they fight, so that they do not stand in one line. When someone who
 * can {@link Trick#LEAD} is with them, they fight the same one together, come from all sides, and cover whoever heals.
 */
final class Squad {
	/** From how far away a bot hears what another one of its side does. */
	private static final double TOGETHER = 24;
	private static final double CALLS_FOR_HELP = 16;
	/** How many have room right around a player. */
	private static final int INNER = 6;
	private static final int OUTER = 11;
	/** The least room between two that nobody leads, in degrees. */
	private static final double GAP = 38;
	private static final int GUARDS = 2;
	/** Whoever leads gets a place before others who are this much closer. */
	private static final double GOES_FIRST = 5;

	private static final double WANTED = 12;
	private static final double KEEPS = 4;
	private static final double HEALS = 6;

	private final List<Brain> members = new ArrayList<>();

	/** What the group wants from one bot. */
	static final class Part {
		/** Who to fight together, or null when it decides by itself. */
		@Nullable LivingEntity focus;
		/** Where to stand around the target, as an angle, or not a number for anywhere. */
		float angle = Float.NaN;
		/** 0 for right next to the target, and more for further out, where it waits for its turn. */
		int ring;
		/** Who it keeps enemies away from, or null. */
		@Nullable Brain covers;
	}

	List<Brain> members() {
		return Collections.unmodifiableList(this.members);
	}

	void add(Brain brain) {
		this.members.add(brain);
	}

	void remove(Brain brain) {
		this.members.remove(brain);
	}

	boolean isEmpty() {
		return this.members.isEmpty();
	}

	/** A number for each of them, for standing around their leader. Those who lead are the closest. */
	int placeOf(Brain brain) {
		int place = 0;

		for (Brain other : this.members) {
			if (other == brain) {
				break;
			}

			if (other.knows(Trick.LEAD) == brain.knows(Trick.LEAD)) {
				place++;
			}
		}

		return brain.knows(Trick.LEAD) ? place : place + (int) this.members.stream().filter(other -> other.knows(Trick.LEAD)).count();
	}

	/** Whoever attacks someone near this bot, or null. */
	@Nullable LivingEntity attackerOf(Brain brain) {
		for (Brain other : this.members) {
			LivingEntity attacker = other == brain || !other.body.isAlive() || other.body.level() != brain.body.level() || !other.body.closerThan(brain.body, CALLS_FOR_HELP)
				? null : other.body.getLastHurtByMob();

			if (attacker != null && brain.focus.isFair(attacker)) {
				return attacker;
			}
		}

		return null;
	}

	// Thinking

	void think() {
		List<Brain> alive = this.members.stream().filter(brain -> brain.body.isAlive()).toList();
		List<Brain> leading = alive.stream().filter(brain -> brain.knows(Trick.LEAD)).toList();
		Map<Brain, LivingEntity> picked = new HashMap<>();

		for (Brain brain : leading) {
			LivingEntity target = this.pick(brain, alive);

			if (target != null) {
				picked.put(brain, target);
			}
		}

		for (Brain brain : alive) {
			Brain captain = closest(brain, leading);
			brain.part.focus = captain == null ? null : picked.get(captain);
			brain.part.angle = Float.NaN;
			brain.part.ring = 0;
			brain.part.covers = null;
		}

		Map<LivingEntity, List<Brain>> groups = new HashMap<>();

		for (Brain brain : alive) {
			LivingEntity target = brain.focus.target();

			if (target != null && !brain.belt.retreats() && !brain.staysAway()) {
				groups.computeIfAbsent(target, key -> new ArrayList<>()).add(brain);
			}
		}

		groups.forEach((target, group) -> spread(target, group, !leading.isEmpty() && group.stream().anyMatch(brain -> closest(brain, leading) != null)));

		if (!leading.isEmpty()) {
			alive.stream().filter(brain -> brain.belt.isHealing() && brain.focus.target() != null).forEach(brain -> cover(brain, alive));
		}
	}

	/** The closest one that is near enough to hear it, also itself. Null when there is none. */
	private static @Nullable Brain closest(Brain brain, List<Brain> leading) {
		return leading.stream()
			.filter(other -> other.body.level() == brain.body.level() && other.body.closerThan(brain.body, TOGETHER))
			.min(Comparator.comparingDouble(other -> other.body.distanceToSqr(brain.body)))
			.orElse(null);
	}

	/** Who one of them wants everyone around it to fight: close, weak, just healing, and above all whoever they should fight. */
	private @Nullable LivingEntity pick(Brain captain, List<Brain> alive) {
		List<LivingEntity> wanted = captain.cause.enemies();
		Set<LivingEntity> all = new LinkedHashSet<>(wanted);

		for (Brain other : alive) {
			LivingEntity attacker = other.body.level() == captain.body.level() && other.body.closerThan(captain.body, TOGETHER) ? other.body.getLastHurtByMob() : null;

			if (attacker != null) {
				all.add(attacker);
			}
		}

		LivingEntity best = null;
		double lowest = Double.MAX_VALUE;

		for (LivingEntity enemy : all) {
			if (!captain.focus.isFair(enemy)) {
				continue;
			}

			double score = captain.body.distanceTo(enemy) + Math.min(20, enemy.getHealth()) / 2;
			score -= !wanted.isEmpty() && enemy == wanted.getFirst() ? WANTED : 0;
			score -= enemy == captain.focus.target() ? KEEPS : 0;
			score -= enemy.isUsingItem() && !enemy.isBlocking() ? HEALS : 0;

			if (score < lowest) {
				best = enemy;
				lowest = score;
			}
		}

		return best;
	}

	/** Gives everyone a place around the target: the closest ones next to it, and the others in circles behind them. */
	private static void spread(LivingEntity target, List<Brain> group, boolean surrounds) {
		if (group.size() == 1) {
			return;
		}

		// The best ones do not wait behind the others.
		group.sort(Comparator.comparingDouble(brain -> brain.body.distanceTo(target) - (brain.knows(Trick.LEAD) ? GOES_FIRST : 0)));
		// Around something large there is more room.
		int room = INNER + (int) (Math.max(0, target.getBbWidth() - 0.6) * 4);
		int start = 0;

		for (int ring = 0; start < group.size(); ring++) {
			int end = Math.min(group.size(), start + room);
			List<Brain> circle = group.subList(start, end);

			for (Brain brain : circle) {
				brain.part.ring = ring;
			}

			place(target, new ArrayList<>(circle), surrounds);
			start = end;
			room = OUTER + ring * INNER;
		}
	}

	private static double angleOf(LivingEntity target, Brain brain) {
		return Mth.atan2(brain.body.getZ() - target.getZ(), brain.body.getX() - target.getX());
	}

	private static void place(LivingEntity target, List<Brain> circle, boolean surrounds) {
		circle.sort(Comparator.comparingDouble(brain -> angleOf(target, brain)));
		int count = circle.size();
		double full = Mth.TWO_PI;

		if (surrounds && count > 1) {
			double step = full / count;
			double sin = 0;
			double cos = 0;

			// Turns the whole circle so that all of them together have the shortest way.
			for (int i = 0; i < count; i++) {
				double off = angleOf(target, circle.get(i)) - i * step;
				sin += Math.sin(off);
				cos += Math.cos(off);
			}

			double turn = Mth.atan2(sin, cos);

			for (int i = 0; i < count; i++) {
				circle.get(i).part.angle = (float) (turn + i * step);
			}

			return;
		}

		double gap = Math.min(Math.toRadians(GAP), full / Math.max(1, count));
		double[] angles = circle.stream().mapToDouble(brain -> angleOf(target, brain)).toArray();

		// Only pushes those apart who are too close to each other. They stay on the side that they came from.
		for (int pass = 0; pass < 3; pass++) {
			for (int i = 0; i + 1 < count; i++) {
				double missing = gap - (angles[i + 1] - angles[i]);

				if (missing > 0) {
					angles[i] -= missing / 2;
					angles[i + 1] += missing / 2;
				}
			}
		}

		for (int i = 0; i < count; i++) {
			circle.get(i).part.angle = (float) angles[i];
		}
	}

	/** Sends the closest ones who are fine to stand in front of someone who heals. */
	private static void cover(Brain healing, List<Brain> alive) {
		alive.stream()
			.filter(brain -> brain != healing && brain.part.covers == null && !brain.belt.isHealing() && !brain.knows(Trick.LEAD) && brain.focus.target() == healing.focus.target()
				&& brain.body.level() == healing.body.level() && brain.body.closerThan(healing.body, TOGETHER))
			.sorted(Comparator.comparingDouble(brain -> brain.body.distanceToSqr(healing.body)))
			.limit(GUARDS)
			.forEach(brain -> brain.part.covers = healing);
	}
}
