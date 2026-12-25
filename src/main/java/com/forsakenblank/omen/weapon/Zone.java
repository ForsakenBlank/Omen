package com.forsakenblank.omen.weapon;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * The area that a strike hits. A circle when both ends are the same, and otherwise a row from one end to the other.
 *
 * @param radius how far from the middle something can come down, or half of the width of a row
 * @param reach  how much further the explosions go
 */
public record Zone(Vec3 from, Vec3 to, double radius, double reach) {
	/** A row never starts closer to whoever fires it than this. */
	private static final double CLEARANCE = 6;

	public static final StreamCodec<ByteBuf, Zone> CODEC = StreamCodec.composite(
		Vec3.STREAM_CODEC, Zone::from,
		Vec3.STREAM_CODEC, Zone::to,
		ByteBufCodecs.DOUBLE, Zone::radius,
		ByteBufCodecs.DOUBLE, Zone::reach,
		Zone::new);

	/**
	 * How large the area of a weapon is, wherever it is aimed.
	 *
	 * @param length of a row, or 0 for a circle
	 */
	public record Size(double radius, double length, double reach) {
		public static final StreamCodec<ByteBuf, Size> CODEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Size::radius,
			ByteBufCodecs.DOUBLE, Size::length,
			ByteBufCodecs.DOUBLE, Size::reach,
			Size::new);
	}

	/** A row ends at the target when there is enough room before it, and otherwise goes on behind it. */
	public static Zone at(Vec3 shooter, Vec3 target, Size size) {
		if (size.length <= 0) {
			return new Zone(target, target, size.radius, size.reach);
		}

		Vec3 way = new Vec3(target.x - shooter.x, 0, target.z - shooter.z);
		double distance = way.length();
		Vec3 along = distance < 0.01 ? new Vec3(1, 0, 0) : way.scale(1 / distance);
		Vec3 start = new Vec3(shooter.x, target.y, shooter.z).add(along.scale(Math.max(CLEARANCE, distance - size.length)));
		return new Zone(start, start.add(along.scale(size.length)), size.radius, size.reach);
	}

	public boolean isRow() {
		return !this.from.equals(this.to);
	}

	public double length() {
		return this.from.distanceTo(this.to);
	}

	/** To the side of a row, with the length 1. */
	public Vec3 side() {
		Vec3 along = this.to.subtract(this.from).normalize();
		return new Vec3(-along.z, 0, along.x);
	}

	/** A place on the way from one end to the other, from 0 to 1. */
	public Vec3 along(double part) {
		return this.from.lerp(this.to, part);
	}
}
