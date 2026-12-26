package com.forsakenblank.omen.bot.brain;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Works out where to look so that something that is shot or thrown gets somewhere. */
final class Ballistics {
	/** What gravity takes off the speed of arrows, and of snowballs, eggs and pearls, in every tick. */
	static final double ARROW = 0.05;
	static final double THROWN = 0.03;
	private static final double DRAG = 0.99;
	private static final int LONGEST_FLIGHT = 100;
	private static final int TRIES = 6;
	private static final double STEEPEST = 1.4;

	private Ballistics() {
	}

	record Look(float yaw, float pitch) {
	}

	/**
	 * @param way     from the hand to where it should get
	 * @param speed   blocks per tick at the start
	 * @param gravity {@link #ARROW}, {@link #THROWN}, or 0 for what flies straight on
	 * @return null when it does not get there
	 */
	static @Nullable Look aim(Vec3 way, double speed, double gravity) {
		double away = way.horizontalDistance();
		double angle = Mth.atan2(way.y, away);

		// Every try gets closer to it.
		for (int tries = 0; gravity > 0 && tries < TRIES; tries++) {
			double height = height(angle, away, speed, gravity);

			if (Double.isNaN(height)) {
				return null;
			}

			angle += Mth.atan2(way.y - height, away);
		}

		return Math.abs(angle) > STEEPEST && gravity > 0 ? null : new Look(Footwork.yawOf(way), (float) -Math.toDegrees(angle));
	}

	/** How high it is after this many blocks, or not a number when it never gets there. */
	private static double height(double angle, double away, double speed, double gravity) {
		double ahead = Math.cos(angle) * speed;
		double up = Math.sin(angle) * speed;
		double x = 0;
		double y = 0;

		for (int tick = 0; tick < LONGEST_FLIGHT; tick++) {
			if (x + ahead >= away) {
				return y + up * (away - x) / Math.max(ahead, 1.0E-6);
			}

			x += ahead;
			y += up;
			ahead *= DRAG;
			up = up * DRAG - gravity;
		}

		return Double.NaN;
	}
}
