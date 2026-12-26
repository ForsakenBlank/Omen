package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.setting.Choice;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** SWP-11: where the TNT of a nuke comes down. The UI draws its pictures from the same places. */
public enum Formation implements Choice {
	/** Clean rings. */
	ORIGINAL("Original"),
	/** Rings that are broken into short pieces, which are a bit closer or further away. */
	RINGS("Rings"),
	/** The same, but twice as wide. */
	DOUBLE_RINGS("Double rings"),
	/** Many lines from the middle outwards, a bit bent. */
	FLOWER("Flower");

	/** Nothing comes down further away than this. */
	public static final int MOST_RADIUS = 100;
	/** How many lie next to each other in one piece of a broken ring. */
	private static final int PIECE = 6;
	/** How far a piece can be away from its ring, as a part of the distance between two rings. */
	private static final double PIECE_SHIFT = 0.45;
	private static final double SINGLE_SHIFT = 0.12;
	private static final int PETALS = 16;
	/** How many a petal has at least, so that it still looks like one. */
	private static final int LEAST_IN_PETAL = 4;
	/** How far the end of a petal is turned at most, in radians. */
	private static final double BEND = 0.3;

	private final String label;

	Formation(String label) {
		this.label = label;
	}

	@Override
	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String label() {
		return this.label;
	}

	/**
	 * One piece of TNT, seen from the middle.
	 *
	 * @param ring counts from the middle outwards, starting at 0. Those with a lower one come down first
	 */
	public record Spot(int ring, double x, double z) {
		private static Spot at(int ring, double angle, double distance) {
			return new Spot(ring, Math.cos(angle) * distance, Math.sin(angle) * distance);
		}
	}

	/** How far it reaches with this radius in the settings. */
	public double reach(double radius) {
		return this == DOUBLE_RINGS ? Math.min(MOST_RADIUS, radius * 2) : radius;
	}

	/**
	 * All places, in the order in which they are due.
	 *
	 * @param radius the one from the settings
	 */
	public List<Spot> places(int amount, int rings, double radius, RandomSource random) {
		return switch (this) {
			case ORIGINAL -> rings(amount, rings, this.reach(radius), false, random);
			case RINGS, DOUBLE_RINGS -> rings(amount, rings, this.reach(radius), true, random);
			case FLOWER -> flower(amount, rings, this.reach(radius), random);
		};
	}

	private static List<Spot> rings(int amount, int rings, double radius, boolean broken, RandomSource random) {
		List<Spot> spots = new ArrayList<>(amount);
		// One in the middle, and the others so that they are equally far apart in every ring.
		int parts = rings * (rings - 1) / 2;
		double between = rings == 1 ? radius / 2 : radius / (rings - 1);
		int given = 0;

		for (int ring = 0; ring < rings; ring++) {
			int until = rings == 1 ? amount : 1 + (int) Math.round((amount - 1.0) * ring * (ring + 1) / 2 / parts);
			int count = Math.min(amount, until) - given;
			double distance = rings == 1 ? radius : radius * ring / (rings - 1);
			double turn = random.nextDouble() * Mth.TWO_PI;
			double shift = 0;

			for (int i = 0; i < count; i++) {
				double own = 0;

				// The one in the middle stays there.
				if (broken && distance > 0) {
					if (i % PIECE == 0) {
						shift = (random.nextDouble() * 2 - 1) * PIECE_SHIFT * between;
					}

					own = shift + (random.nextDouble() * 2 - 1) * SINGLE_SHIFT * between;
				}

				spots.add(Spot.at(ring, turn + Mth.TWO_PI * i / count, Math.min(radius, distance + own)));
			}

			given += count;
		}

		return spots;
	}

	private static List<Spot> flower(int amount, int rings, double radius, RandomSource random) {
		int petals = Mth.clamp(amount / LEAST_IN_PETAL, 1, PETALS);
		double turn = random.nextDouble() * Mth.TWO_PI;
		double[] bends = new double[petals];

		for (int petal = 0; petal < petals; petal++) {
			bends[petal] = (random.nextDouble() * 2 - 1) * BEND;
		}

		List<Spot> spots = new ArrayList<>(amount);
		int steps = Mth.positiveCeilDiv(amount, petals);

		for (int i = 0; i < amount; i++) {
			int petal = i % petals;
			// 1 at the end of a petal.
			double part = (i / petals + 1.0) / steps;
			double angle = turn + Mth.TWO_PI * petal / petals + bends[petal] * part;
			spots.add(Spot.at((int) Math.round(part * (rings - 1)), angle, radius * part));
		}

		return spots;
	}
}
