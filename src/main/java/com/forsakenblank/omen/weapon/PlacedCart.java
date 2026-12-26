package com.forsakenblank.omen.weapon;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** A burning minecart with TNT that somebody put on the ground. It needs no rail, and goes off when its fuse is over. */
final class PlacedCart extends StrikeMinecart {
	private static final double GRAVITY = 0.04;
	private static final double DRAG = 0.95;

	private int fuse;

	/** @param fuse in ticks */
	PlacedCart(Strike strike, Vec3 place, float yaw, int fuse, Blast blast) {
		super(strike, blast);
		this.fuse = fuse;
		this.setInitialPos(place.x, place.y, place.z);
		this.setYRot(yaw);
	}

	@Override
	public void tick() {
		this.burn();

		if (this.fuse-- <= 0) {
			this.goOff();
			return;
		}

		// The block under it can be gone by now.
		Vec3 speed = new Vec3(0, (this.getDeltaMovement().y - GRAVITY) * DRAG, 0);
		this.setDeltaMovement(speed);
		this.move(MoverType.SELF, speed);
	}
}
