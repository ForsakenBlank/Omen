package com.forsakenblank.omen.bot.motion;

import com.forsakenblank.omen.bot.motion.Axis.Spot;

/**
 * One tick of a move, seen from whoever it is against, see {@link Axis}.
 *
 * @param yaw   where they look, seen from the way to the target
 * @param pitch where they look, up or down like always
 * @param flags {@link #GROUND} and the others
 */
public record Frame(Spot spot, float yaw, float pitch, int flags) {
	public static final int GROUND = 1;
	public static final int GLIDES = 2;
	public static final int WET = 4;
	public static final int SPRINTS = 8;
	public static final int SNEAKS = 16;
	private static final int ALL = 31;
	/** Nothing in a move can be further away than this. */
	private static final double FURTHEST = 512;
	private static final int PARTS = 6;

	public boolean has(int flag) {
		return (this.flags & flag) != 0;
	}

	Frame turned(double angle) {
		return new Frame(this.spot.turned(angle), Axis.wrap(this.yaw + (float) Math.toDegrees(angle)), this.pitch, this.flags);
	}

	/** Short, because a move has 20 of them for every second. */
	String write() {
		return this.spot.write() + " " + Spot.number(this.yaw) + " " + Spot.number(this.pitch) + " " + this.flags;
	}

	/** Refuses with any exception what is not possible. */
	static Frame read(String text) {
		String[] parts = text.split(" ");

		if (parts.length != PARTS) {
			throw new IllegalArgumentException("A frame needs other numbers: " + text);
		}

		int flags = Integer.parseInt(parts[PARTS - 1]);
		return new Frame(Spot.read(parts, 0), limit(Double.parseDouble(parts[3]), 360), limit(Double.parseDouble(parts[4]), 90), flags & ALL);
	}

	static float limit(double value, double most) {
		if (!Double.isFinite(value) || Math.abs(value) > most) {
			throw new IllegalArgumentException(value + " is not possible");
		}

		return (float) value;
	}

	static double place(String text) {
		return limit(Double.parseDouble(text), FURTHEST);
	}
}
