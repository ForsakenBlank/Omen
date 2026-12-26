package com.forsakenblank.omen.weapon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * A minecart with TNT that was shot out of a portal. It goes off at the first thing that it hits. For every player's game it is a
 * normal one with a burning fuse. Everything that makes a normal one explode by itself is off, because that would ask no rules.
 */
final class StrikeCart extends MinecartTNT implements Explosive {
	private static final double GRAVITY = 0.03;
	/** How high its way goes at most above the straight line, as a part of the distance. Otherwise a slow one would fly up into the clouds. */
	private static final double CURVE = 0.1;
	private static final double FAR_BELOW = 16;
	/** What tells the games of players that the fuse burns. */
	private static final byte BURNS = 10;
	/** How much wider than itself it hits someone, so that it does not fly past them between two ticks. */
	private static final double CLOSE = 0.15;

	private final Strike strike;
	private final Blast blast;
	private final double gravity;
	/** It hit something, and goes off as soon as there is time for it. */
	private boolean landed;
	private boolean told;

	/**
	 * Flies from one place to another in a light curve.
	 *
	 * @param speed in blocks per tick
	 */
	StrikeCart(Strike strike, Vec3 from, Vec3 to, double speed, Blast blast) {
		super(EntityType.TNT_MINECART, strike.level());
		this.strike = strike;
		this.blast = blast;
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

		if (!this.told) {
			this.told = true;
			this.level().broadcastEntityEvent(this, BURNS);
		}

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

	private void goOff() {
		if (this.strike.mayExplode()) {
			this.discard();
			this.strike.explode(this, new Vec3(this.getX(), this.getY(0.5), this.getZ()), this.blast, null);
		}
	}

	/** Goes off on top of the bubble. */
	@Override
	public void caught() {
		this.landed = true;
	}

	// What a normal one does

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean riding) {
		return false;
	}

	/** Others of the same strike must not throw it around. */
	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	/** Nobody can break it, and get a cart for it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canCollideWith(Entity other) {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float times, DamageSource source) {
		return false;
	}

	@Override
	protected void explode(@Nullable DamageSource source, double speed) {
	}
}
