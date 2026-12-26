package com.forsakenblank.omen.bot.brain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Decides when a bot throws an ender pearl, and works out how it has to be thrown to land where it should. */
final class Pearls {
	/** How a pearl flies in Minecraft. */
	private static final double SPEED = 1.5;
	private static final double GRAVITY = 0.03;
	private static final double DRAG = 0.99;
	private static final int LONGEST_FLIGHT = 120;
	private static final int STEEPEST = 88;
	private static final int PITCH_STEP = 2;
	private static final double PRECISE = 1.2;

	private static final int PAUSE = 80;
	private static final int LONG_PAUSE = 260;
	private static final double RUNS_AWAY = 0.1;
	private static final double FAR = 14;
	private static final double WORTH_IT = 8;
	/** How far it throws one to get away. */
	private static final int REFUGE = 18;
	private static final double FURTHEST = 45;
	/** From how far away bots without this trick think of it. */
	private static final double CATCH_UP = 18;
	private static final int STUCK = 30;
	private static final double BEHIND_LEADER = 12;
	private static final double FALLING = -0.6;
	private static final double DEEPEST = 60;
	/** A fall of this many blocks is worth a pearl, and a shorter one only when it could kill. */
	private static final double DEEP = 11;
	private static final double HURTS_LITTLE = 0.4;

	private final Brain brain;
	private final ServerPlayer body;
	private long nextAt;
	private boolean savedItself;

	Pearls(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	private record Throw(float pitch, int ticks) {
	}

	/** Saves it from a deep fall. The pearl has to be faster than it is, so this cannot wait until it thinks again. */
	void tick() {
		if (this.body.onGround() || this.body.fallDistance < 3) {
			this.savedItself = false;
			return;
		}

		if (this.savedItself || !this.brain.knows(Trick.PEARLS) || this.body.getDeltaMovement().y > FALLING || this.body.isInWater() || !this.brain.belt.has(Items.ENDER_PEARL)) {
			return;
		}

		double left = Ground.depth(this.body.level(), this.body.position(), DEEPEST);
		double damage = this.body.fallDistance + left - 3;
		Vec3 landing = this.body.position().subtract(0, left + 0.2, 0);

		// The void needs no pearl, and water is soft.
		if (left >= DEEPEST || !this.body.level().getFluidState(BlockPos.containing(landing)).isEmpty() || damage < DEEP - 3 && damage * HURTS_LITTLE < this.body.getHealth()) {
			return;
		}

		this.savedItself = this.fire(this.body.getYRot(), 90);
	}

	void think() {
		if (this.brain.now() < this.nextAt || this.brain.belt.isEating() || !this.body.onGround() && !this.body.isInWater() || !this.brain.belt.has(Items.ENDER_PEARL)) {
			return;
		}

		LivingEntity target = this.brain.focus.target();

		if (!this.brain.knows(Trick.PEARLS)) {
			// Others only use one to catch up, when they think of it.
			if (target != null && this.brain.senses.sees() && !this.body.closerThan(target, CATCH_UP) && this.body.closerThan(target, FURTHEST)
				&& this.body.getRandom().nextFloat() < this.brain.skill().items() * 0.1F) {
				this.throwAt(this.inFrontOf(target));
			}
		} else if (this.brain.belt.retreats()) {
			Vec3 refuge = target == null || !this.body.closerThan(target, WORTH_IT) ? null : this.brain.footwork.findRefuge(target.position(), REFUGE, this.brain.cause.leader() != target);

			if (refuge != null) {
				this.throwAt(refuge);
			}
		} else if (target != null) {
			this.chase(target);
		} else {
			LivingEntity leader = this.brain.cause.leader();

			if (leader != null && this.brain.navigator.stuckFor() >= STUCK && leader.level() == this.body.level() && !this.body.closerThan(leader, BEHIND_LEADER)) {
				this.climbOut(leader.position());
			}
		}
	}

	private void chase(LivingEntity target) {
		double distance = this.body.distanceTo(target);
		boolean unreachable = this.brain.navigator.cannotGoOn() || this.brain.navigator.stuckFor() >= STUCK;

		if (distance > FURTHEST || distance < WORTH_IT && !unreachable) {
			return;
		}

		if (this.brain.senses.sees()) {
			Vec3 away = target.position().subtract(this.body.position()).normalize();
			boolean runs = this.brain.senses.speed().dot(away) > RUNS_AWAY;

			if ((runs || unreachable || distance > FAR) && !this.throwAt(this.inFrontOf(target)) && unreachable) {
				this.climbOut(target.position());
			}
		} else if (unreachable) {
			this.climbOut(target.position());
		}
	}

	/** A bit before where the target will be when the pearl lands. */
	private Vec3 inFrontOf(LivingEntity target) {
		Vec3 place = this.brain.senses.place();
		double flight = place.distanceTo(this.body.position()) / SPEED * 1.2;
		Vec3 later = place.add(this.brain.senses.speed().multiply(flight, 0, flight));
		Vec3 back = this.body.position().subtract(later).horizontal().normalize().scale(1.5);
		Vec3 found = Ground.find(this.body.level(), later.x + back.x, later.y, later.z + back.z, 2, 4);
		return found == null ? later : found;
	}

	/** Gets out of a hole: to the closest place that is higher and can be seen, or else as steep as possible. */
	private void climbOut(Vec3 wanted) {
		this.nextAt = this.brain.now() + STUCK;
		ServerLevel level = this.body.level();
		Vec3 best = null;
		double closest = Double.MAX_VALUE;

		for (int direction = 0; direction < 8; direction++) {
			double angle = direction * Math.PI / 4;

			for (int distance = 2; distance <= 6; distance += 2) {
				Vec3 place = Ground.find(level, this.body.getX() + Math.cos(angle) * distance, this.body.getY() + 4, this.body.getZ() + Math.sin(angle) * distance, 4, 3);

				if (place != null && place.y > this.body.getY() + 0.9 && place.distanceToSqr(wanted) < closest && Ground.isVisible(level, this.body.getEyePosition(), place.add(0, 1, 0))) {
					best = place;
					closest = place.distanceToSqr(wanted);
				}
			}
		}

		if (best != null && this.throwAt(best)) {
			return;
		}

		Vec3 eyes = this.body.getEyePosition();

		// Between narrow walls the only way is nearly straight up.
		if (Ground.isVisible(level, eyes, eyes.add(0, 12, 0))) {
			this.fire(yawTo(wanted.subtract(this.body.position())), -86);
		}
	}

	private static float yawTo(Vec3 way) {
		return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
	}

	/** Gives false when there is no way to throw it there. */
	boolean throwAt(Vec3 place) {
		Vec3 way = place.subtract(this.body.getEyePosition().subtract(0, 0.1, 0));
		float yaw = yawTo(way);
		Throw best = this.aim(way, yaw);
		return best != null && this.fire(yaw, best.pitch);
	}

	private boolean fire(float yaw, float pitch) {
		this.nextAt = this.brain.now() + (this.brain.knows(Trick.PEARLS) ? PAUSE : LONG_PAUSE) + this.body.getRandom().nextInt(PAUSE / 2);
		this.brain.footwork.lookAt(yaw, pitch);
		return this.brain.belt.throwPearl();
	}

	/** Tries every angle, and takes the fastest way that comes close enough and has nothing in between. */
	private @Nullable Throw aim(Vec3 way, float yaw) {
		Throw best = null;

		for (int pitch = -STEEPEST; pitch <= STEEPEST; pitch += PITCH_STEP) {
			int ticks = this.flightTo(way, pitch);

			if (ticks > 0 && (best == null || ticks < best.ticks) && this.isFree(yaw, pitch, ticks)) {
				best = new Throw(pitch, ticks);
			}
		}

		return best;
	}

	/** After how many ticks a pearl comes down there, or -1 when it misses. */
	private int flightTo(Vec3 way, float pitch) {
		double distance = way.horizontalDistance();
		double ahead = Math.cos(Math.toRadians(pitch)) * SPEED;
		double up = -Math.sin(Math.toRadians(pitch)) * SPEED;
		double x = 0;
		double y = 0;

		for (int tick = 1; tick <= LONGEST_FLIGHT; tick++) {
			up = (up - GRAVITY) * DRAG;
			ahead *= DRAG;
			double before = y;
			x += ahead;
			y += up;

			if (x >= distance) {
				double part = ahead < 1.0E-6 ? 1 : 1 - (x - distance) / ahead;
				return Math.abs(before + (y - before) * part - way.y) < PRECISE ? tick : -1;
			}

			// Too deep to still get there.
			if (up < 0 && y < way.y - 6) {
				return -1;
			}
		}

		return -1;
	}

	private boolean isFree(float yaw, float pitch, int ticks) {
		Vec3 speed = Vec3.directionFromRotation(pitch, yaw).scale(SPEED);
		Vec3 place = this.body.getEyePosition().subtract(0, 0.1, 0);
		Vec3 checked = place;

		// The last bit is allowed to touch something, because that is where it lands.
		for (int tick = 1; tick < ticks - 1; tick++) {
			speed = speed.subtract(0, GRAVITY, 0).scale(DRAG);
			place = place.add(speed);

			if (tick % 3 == 0 || tick == ticks - 2) {
				if (!Ground.isVisible(this.body.level(), checked, place)) {
					return false;
				}

				checked = place;
			}
		}

		return true;
	}
}
