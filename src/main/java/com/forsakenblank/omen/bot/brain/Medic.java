package com.forsakenblank.omen.bot.brain;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** {@link Trick#HEAL}: goes to whoever of its side is hurt, throws a splash potion at their feet, and stays behind the others meanwhile. */
final class Medic extends Craft {
	private static final double FURTHEST = 28;
	/** A potion does not fly further than this. */
	private static final double THROWS_WITHIN = 4.5;
	private static final double CLOSE_ENOUGH = 2.5;
	/** How many blocks count as much as one percent of health. */
	private static final double NEARER = 0.01;
	private static final double STAYS_BEHIND = 10;
	/** Closer than this it fights back. */
	private static final double CORNERED = 3.6;
	private static final int REFUSED = 40;
	private static final int STUCK = 80;
	private static final int TRIES_AGAIN = 200;

	/** How splash potions fly in Minecraft. */
	private static final double SPEED = 0.5;
	private static final double GRAVITY = 0.05;
	private static final double DRAG = 0.99;
	private static final double HIGHER = 20;
	private static final int LONGEST_FLIGHT = 40;

	private @Nullable LivingEntity patient;
	private long nextAt;
	/** Who it could not get to, and until when it does not try again. */
	private @Nullable LivingEntity unreachable;
	private long triesAgainAt;

	Medic(Brain brain) {
		super(brain);
	}

	/** Who it wants to help now. That can be itself. Null for nobody. */
	@Nullable LivingEntity patient() {
		return this.patient;
	}

	boolean hasPotions() {
		return this.brain.belt.has(Items.SPLASH_POTION);
	}

	/** How close it goes to someone. */
	double closeEnough() {
		return CLOSE_ENOUGH;
	}

	@Override
	void think() {
		if (this.patient != null && this.patient != this.body && this.brain.navigator.stuckFor() >= STUCK) {
			this.unreachable = this.patient;
			this.triesAgainAt = this.brain.now() + TRIES_AGAIN;
		} else if (this.brain.now() >= this.triesAgainAt) {
			this.unreachable = null;
		}

		this.patient = this.hasPotions() ? this.choose() : null;
	}

	private @Nullable LivingEntity choose() {
		LivingEntity best = this.needsHelp(this.body) ? this.body : null;
		double lowest = best == null ? Double.MAX_VALUE : share(this.body);

		for (LivingEntity friend : this.brain.cause.friends()) {
			if (friend == this.unreachable || !Senses.isThere(this.body, friend) || !this.needsHelp(friend) || !this.body.closerThan(friend, FURTHEST)) {
				continue;
			}

			double score = share(friend) + this.body.distanceTo(friend) * NEARER;

			if (score < lowest) {
				best = friend;
				lowest = score;
			}
		}

		return best;
	}

	private boolean needsHelp(LivingEntity friend) {
		return friend.isAlive() && share(friend) < this.brain.habits().helpsBelow();
	}

	private static double share(LivingEntity friend) {
		return friend.getHealth() / friend.getMaxHealth();
	}

	@Override
	boolean tick() {
		if (this.patient != null && this.brain.now() >= this.nextAt && !this.brain.belt.isEating() && this.heal(this.patient)) {
			return true;
		}

		LivingEntity target = this.brain.focus.target();

		// On the way to someone it walks like always, and without potions it fights like everyone else.
		if (target == null || this.patient != null && this.patient != this.body || !this.hasPotions() || !this.brain.senses.sees() || this.brain.belt.isHealing()
			|| !this.body.closerThan(target, STAYS_BEHIND + 1) || this.body.closerThan(target, CORNERED)) {
			return false;
		}

		this.brain.belt.hold(Belt.SWORD);
		this.brain.footwork.watch(target);
		this.brain.footwork.hover(target, STAYS_BEHIND, 1);
		return true;
	}

	/** Throws a potion at someone who is close enough. Gives false when it did not. */
	private boolean heal(LivingEntity friend) {
		if (!friend.isAlive() || friend.level() != this.body.level() || friend != this.body && (!this.body.closerThan(friend, THROWS_WITHIN) || !this.body.hasLineOfSight(friend))) {
			return false;
		}

		Vec3 way = friend == this.body ? Vec3.ZERO : friend.position().subtract(this.body.getEyePosition());
		this.brain.belt.lower();
		this.brain.footwork.lookAt(friend == this.body ? this.body.getYRot() : Footwork.yawOf(way), friend == this.body ? 90 : pitchTo(way));
		boolean thrown = this.brain.belt.use(Items.SPLASH_POTION, Belt.TOOL);
		this.brain.belt.hold(Belt.SWORD);
		this.nextAt = this.brain.now() + (thrown ? this.brain.habits().potionPause() + this.brain.skill().pause() : REFUSED);
		return thrown;
	}

	/** The way to look at which a potion comes down closest to there. */
	private static float pitchTo(Vec3 way) {
		double away = way.horizontalDistance();
		float best = 0;
		double closest = Double.MAX_VALUE;

		for (int pitch = -60; pitch <= 88; pitch += 4) {
			// A potion is thrown a bit higher than where someone looks.
			double ahead = Math.cos(Math.toRadians(pitch));
			double up = -Math.sin(Math.toRadians(pitch - HIGHER));
			double length = Math.sqrt(ahead * ahead + up * up);
			ahead *= SPEED / length;
			up *= SPEED / length;
			double x = 0;
			double y = 0;

			for (int tick = 0; tick < LONGEST_FLIGHT && y > way.y - 1; tick++) {
				up = (up - GRAVITY) * DRAG;
				ahead *= DRAG;
				x += ahead;
				y += up;
				double off = Mth.square(x - away) + Mth.square(y - way.y);

				if (off < closest) {
					closest = off;
					best = pitch;
				}
			}
		}

		return best;
	}
}
