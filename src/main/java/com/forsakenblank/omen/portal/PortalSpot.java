package com.forsakenblank.omen.portal;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a portal is and how it stands. All sides of it are counted from its middle.
 *
 * @param yaw   where its front looks, like for an entity
 * @param pitch how far the front is tilted down
 * @param scale 1 is as large as the smallest portal in Minecraft, with a frame of 4 x 5 blocks
 */
public record PortalSpot(Vec3 centre, float yaw, float pitch, double scale) {
	/** Of the frame, in blocks at a scale of 1. */
	static final int WIDTH = 4;
	static final int HEIGHT = 5;
	/** From the middle to a corner of the frame. Whatever way two portals are turned, they never touch when their middles are further apart than this for both. */
	private static final double REACH = Math.sqrt(WIDTH * WIDTH + HEIGHT * HEIGHT + 1) / 2;
	private static final double GAP = 0.3;

	/** Straight out of the front, with the length 1. */
	public Vec3 front() {
		return Vec3.directionFromRotation(this.pitch, this.yaw);
	}

	/** On the ground in the middle of the opening. Only makes sense for one that stands. */
	public Vec3 threshold() {
		return this.centre.subtract(0, HEIGHT / 2.0 * this.scale, 0);
	}

	boolean overlaps(PortalSpot other) {
		double apart = REACH * (this.scale + other.scale) + GAP;
		return this.centre.distanceToSqr(other.centre) < apart * apart;
	}

	/** Where a point of the portal is in the world, with x to the side, y up and z out of the front. */
	Vec3 at(double x, double y, double z) {
		Vector3f point = new Quaternionf().rotationYXZ(-this.yaw * Mth.DEG_TO_RAD, this.pitch * Mth.DEG_TO_RAD, 0)
			.transform(new Vector3f((float) (x * this.scale), (float) (y * this.scale), (float) (z * this.scale)));
		return this.centre.add(point.x, point.y, point.z);
	}
}
