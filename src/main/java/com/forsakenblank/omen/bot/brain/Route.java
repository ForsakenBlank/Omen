package com.forsakenblank.omen.bot.brain;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A way to somewhere, block by block.
 *
 * @param steps   where the feet go, starting with where it was found from. Never empty
 * @param goal    where it was meant to lead
 * @param reaches if it really gets there. Otherwise it ends at the closest place
 */
record Route(List<BlockPos> steps, Vec3 goal, boolean reaches) {
	/** The middle of the block at one of the steps. */
	Vec3 place(int step) {
		return Vec3.atBottomCenterOf(this.steps.get(step));
	}

	int size() {
		return this.steps.size();
	}

	/** If there is a gap before this step that has to be jumped over. */
	boolean isLeap(int step) {
		if (step == 0) {
			return false;
		}

		BlockPos from = this.steps.get(step - 1);
		BlockPos to = this.steps.get(step);
		return Math.max(Math.abs(from.getX() - to.getX()), Math.abs(from.getZ() - to.getZ())) > 1;
	}

	/** If it goes straight up or down to this step, on a ladder or in water. */
	boolean isVertical(int step) {
		return step > 0 && this.steps.get(step - 1).getX() == this.steps.get(step).getX() && this.steps.get(step - 1).getZ() == this.steps.get(step).getZ();
	}

	/** The rest of the way from one of the steps on. */
	Route from(int step) {
		return new Route(this.steps.subList(step, this.steps.size()), this.goal, this.reaches);
	}
}
