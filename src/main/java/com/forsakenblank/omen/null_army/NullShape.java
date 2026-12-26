package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.setting.Choice;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** How null members stand around their leader in a formation. It turns with the leader. */
public enum NullShape implements Choice {
	CIRCLE("circle", "Circle"),
	LINE("line", "Line"),
	TRIANGLE("triangle", "Triangle");

	/** Between two of them who stand next to each other. */
	private static final double GAP = 1.5;
	/** Between two rows, and between the leader and the first one. */
	private static final double ROW = 1.8;
	private static final double SMALLEST_CIRCLE = 2.5;
	private static final int LONGEST_LINE = 15;

	private final String id;
	private final String label;

	NullShape(String id, String label) {
		this.id = id;
		this.label = label;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	/**
	 * Where one of them stands.
	 *
	 * @param number starting at 0
	 * @param count  how many there are
	 * @param yaw    where the leader looks
	 */
	Vec3 place(Vec3 leader, float yaw, int number, int count) {
		Vec2 place = this.offset(number, count);
		double sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
		double cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
		return leader.add(-sin * place.y - cos * place.x, 0, cos * place.y - sin * place.x);
	}

	/** To the right of the leader, and to the front. */
	private Vec2 offset(int number, int count) {
		return switch (this) {
			case CIRCLE -> {
				double radius = Math.max(SMALLEST_CIRCLE, count * GAP / Mth.TWO_PI);
				double angle = Mth.TWO_PI * number / Math.max(1, count);
				yield new Vec2((float) (Math.sin(angle) * radius), (float) (Math.cos(angle) * radius));
			}
			case LINE -> {
				int row = number / LONGEST_LINE;
				yield inRow(number % LONGEST_LINE, Math.min(LONGEST_LINE, count - row * LONGEST_LINE), row);
			}
			case TRIANGLE -> {
				// The leader is the tip, so the first row has two.
				int row = 0;
				int first = 0;

				while (number >= first + row + 2) {
					first += row + 2;
					row++;
				}

				yield inRow(number - first, Math.min(row + 2, count - first), row);
			}
		};
	}

	private static Vec2 inRow(int number, int length, int row) {
		return new Vec2((float) ((number - (length - 1) / 2.0) * GAP), (float) (-ROW * (row + 1)));
	}
}
