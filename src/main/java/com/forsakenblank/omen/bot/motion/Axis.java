package com.forsakenblank.omen.bot.motion;

import java.util.Locale;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The direction that a move is played in: from where it starts to the target. Everything in a move is seen from the target and
 * from this direction, so that it can be played anywhere and to any side.
 *
 * @param x      the direction, of length 1 and without a height
 * @param mirror 1 like it was recorded, and -1 with left and right the other way around
 */
public record Axis(double x, double z, int mirror) {
	private static final double TOO_CLOSE = 0.3;

	/**
	 * A place seen from the target.
	 *
	 * @param along how many blocks behind the target, or before it when negative
	 * @param side  how many blocks to the left
	 */
	public record Spot(double along, double up, double side) {
		public double distanceTo(Spot other) {
			double alongOff = this.along - other.along;
			double upOff = this.up - other.up;
			double sideOff = this.side - other.side;
			return Math.sqrt(alongOff * alongOff + upOff * upOff + sideOff * sideOff);
		}

		double away() {
			return Math.sqrt(this.along * this.along + this.side * this.side);
		}

		Spot turned(double angle) {
			double sin = Math.sin(angle);
			double cos = Math.cos(angle);
			// To the right when the angle is positive, like the way people look in Minecraft.
			return new Spot(this.along * cos + this.side * sin, this.up, this.side * cos - this.along * sin);
		}

		static String number(double value) {
			String text = String.format(Locale.ROOT, "%.2f", value);
			return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
		}

		String write() {
			return number(this.along) + " " + number(this.up) + " " + number(this.side);
		}

		static Spot read(String[] parts, int from) {
			return new Spot(Frame.place(parts[from]), Frame.place(parts[from + 1]), Frame.place(parts[from + 2]));
		}
	}

	/** @param yaw where it looks, for when it stands right on top of its target */
	public static Axis of(Vec3 start, Vec3 target, float yaw, boolean mirrored) {
		Vec3 way = target.subtract(start).horizontal();
		Vec3 ahead = way.length() < TOO_CLOSE ? Vec3.directionFromRotation(0, yaw) : way.normalize();
		return new Axis(ahead.x, ahead.z, mirrored ? -1 : 1);
	}

	public static float wrap(float degrees) {
		return Mth.wrapDegrees(degrees);
	}

	/** Where a place is in the world, seen from the target. */
	public Vec3 toWorld(Spot spot) {
		double side = spot.side * this.mirror;
		return new Vec3(this.x * spot.along + this.z * side, spot.up, this.z * spot.along - this.x * side);
	}

	/** The other way around. */
	public Spot toSpot(Vec3 off) {
		return new Spot(off.x * this.x + off.z * this.z, off.y, (off.x * this.z - off.z * this.x) * this.mirror);
	}

	/** Its own direction as the way that someone looks. */
	private float yaw() {
		return (float) Math.toDegrees(Mth.atan2(-this.x, this.z));
	}

	public float toWorld(float yaw) {
		return wrap(this.yaw() + yaw * this.mirror);
	}

	public float toYaw(float world) {
		return wrap(world - this.yaw()) * this.mirror;
	}
}
