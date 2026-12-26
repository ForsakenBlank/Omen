package com.forsakenblank.omen.bot.brain;

import net.minecraft.world.phys.Vec3;

/** Works out in advance how someone glides who keeps on looking in one direction, the way Minecraft does it. Starts at 0, so it only knows the way from there. */
final class Gliding {
	private static final double GRAVITY = 0.08;
	/** While someone goes down slower than this, falling does not count. */
	private static final double COUNTS_FROM = -0.5;
	private static final double ROCKET_SPEED = 1.5;

	/** The direction to the side, of length 1. */
	private final double lookX;
	private final double lookZ;
	private final double tilt;
	private final double flat;
	private double speedX;
	private double speedY;
	private double speedZ;
	private double x;
	private double y;
	private double z;
	private double fall;

	/** @param fall how deep they fell until now */
	Gliding(Vec3 speed, double fall, float yaw, float pitch) {
		this.lookX = -Math.sin(Math.toRadians(yaw));
		this.lookZ = Math.cos(Math.toRadians(yaw));
		this.tilt = Math.toRadians(pitch);
		this.flat = Math.cos(this.tilt);
		this.speedX = speed.x;
		this.speedY = speed.y;
		this.speedZ = speed.z;
		this.fall = fall;
	}

	double x() {
		return this.x;
	}

	double y() {
		return this.y;
	}

	double z() {
		return this.z;
	}

	double fall() {
		return this.fall;
	}

	double distanceToSqr(Vec3 place) {
		double offX = place.x - this.x;
		double offY = place.y - this.y;
		double offZ = place.z - this.z;
		return offX * offX + offY * offY + offZ * offZ;
	}

	/** One tick further. @param boosted if a rocket pushes them */
	void tick(boolean boosted) {
		if (boosted) {
			double aheadX = this.lookX * this.flat;
			double aheadY = -Math.sin(this.tilt);
			double aheadZ = this.lookZ * this.flat;
			this.speedX += aheadX * 0.1 + (aheadX * ROCKET_SPEED - this.speedX) * 0.5;
			this.speedY += aheadY * 0.1 + (aheadY * ROCKET_SPEED - this.speedY) * 0.5;
			this.speedZ += aheadZ * 0.1 + (aheadZ * ROCKET_SPEED - this.speedZ) * 0.5;
		}

		double lift = this.flat * this.flat;
		double along = Math.sqrt(this.speedX * this.speedX + this.speedZ * this.speedZ);
		this.speedY += GRAVITY * (lift * 0.75 - 1);

		if (this.speedY < 0) {
			double pushed = this.speedY * -0.1 * lift;
			this.speedX += this.lookX * pushed;
			this.speedY += pushed;
			this.speedZ += this.lookZ * pushed;
		}

		if (this.tilt < 0) {
			double pulled = along * -Math.sin(this.tilt) * 0.04;
			this.speedX -= this.lookX * pulled;
			this.speedY += pulled * 3.2;
			this.speedZ -= this.lookZ * pulled;
		}

		this.speedX = (this.speedX + (this.lookX * along - this.speedX) * 0.1) * 0.99;
		this.speedY *= 0.98;
		this.speedZ = (this.speedZ + (this.lookZ * along - this.speedZ) * 0.1) * 0.99;
		this.x += this.speedX;
		this.y += this.speedY;
		this.z += this.speedZ;
		this.fall = this.speedY > COUNTS_FROM ? Math.min(this.fall, 1) : this.fall - this.speedY;
	}
}
