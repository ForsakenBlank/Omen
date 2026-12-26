package com.forsakenblank.omen.weapon;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * A minecart with TNT that was shot out of a portal. It goes off at the first thing that it hits.
 */
final class StrikeCart extends StrikeMinecart {
	private static final double GRAVITY = 0.03;
	/** How high its way goes at most above the straight line, as a part of the distance. Otherwise a slow one would fly up into the clouds. */
	private static final double CURVE = 0.1;
	private static final double FAR_BELOW = 16;
	/** How much wider than itself it hits someone, so that it does not fly past them between two ticks. */
	private static final double CLOSE = 0.15;

	private final double gravity;
	/** It hit something, and goes off as soon as there is time for it. */
	private boolean landed;

	/**
	 * Flies from one place to another in a light curve.
	 *
	 * @param speed in blocks per tick
	 */
	StrikeCart(Strike strike, Vec3 from, Vec3 to, double speed, Blast blast) {
		super(strike, blast);
		Vec3 way = to.subtract(from);
		double ticks = Math.max(1, Math.round(way.length() / speed));
		// In the middle of its way it is this much times the ticks squared, through 8, above the straight line.
		this.gravity = Math.min(GRAVITY, 8 * CURVE * way.length() / (ticks * ticks));
		// Every tick it falls a bit faster, before it moves.
		Vec3 first = new Vec3(way.x / ticks, way.y / ticks + this.gravity * (ticks + 1) / 2, way.z / ticks);
		this.setInitialPos(from.x, from.y, from.z);
		this.setDeltaMovement(first);
		this.turn(first);
	}

	@Override
	public void tick() {
		if (this.landed) {
			this.goOff();
			return;
		}

		this.burn();
		Vec3 speed = this.getDeltaMovement().subtract(0, this.gravity, 0);
		this.setDeltaMovement(speed);
		this.landed = this.isInTheWay(speed);
		this.move(MoverType.SELF, speed);
		this.turn(speed);

		if (this.landed || this.horizontalCollision || this.verticalCollision) {
			this.landed = true;
			this.goOff();
		} else if (this.getY() < this.level().getMinY() - FAR_BELOW) {
			this.discard();
		}
	}

	/** If someone who it may hurt is on the way of this tick. It flies through everyone else, and through those who hide. */
	private boolean isInTheWay(Vec3 way) {
		return !this.level().getEntities(this, this.getBoundingBox().expandTowards(way).inflate(CLOSE),
			entity -> entity instanceof LivingEntity other && other.canBeSeenByAnyone() && this.strike.mayHurt(other)).isEmpty();
	}

	/** Its long side is where it flies. */
	private void turn(Vec3 speed) {
		this.setYRot((float) Math.toDegrees(Mth.atan2(-speed.z, -speed.x)));
		this.setXRot((float) -Math.toDegrees(Mth.atan2(speed.y, speed.horizontalDistance())));
	}

	/** Goes off on top of the bubble. */
	@Override
	public void caught() {
		this.landed = true;
	}
}
