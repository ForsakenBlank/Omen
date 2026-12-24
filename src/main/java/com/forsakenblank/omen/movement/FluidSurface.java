package com.forsakenblank.omen.movement;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Standing on water and lava. The surface is a tiny bit above the fluid, so that nobody who stands on it is wet, swims or
 * burns. Also works on flowing water and on plants that grow in water.
 */
public final class FluidSurface {
	private static final double GAP = 0.001;
	private static final double SAME = 1.0E-4;

	private FluidSurface() {
	}

	private record Found(FluidState fluid, double height) {
	}

	/**
	 * Lets a movement end on a surface instead of below it.
	 *
	 * @param movement what is left of the movement after hitting blocks
	 * @param wanted   what the movement was before that
	 * @param holds    which fluids the player can stand on now
	 */
	public static Vec3 stop(Player player, Vec3 movement, Vec3 wanted, Predicate<FluidState> holds) {
		if (wanted.y > 0) {
			return movement;
		}

		// From the ground or another surface it goes up a small step, such as in flowing water. Someone who swims has to come out first.
		boolean canStep = player.onGround() && !isWet(player);
		double feet = player.getY();
		double highest = feet + (canStep ? player.maxUpStep() : SAME);
		AABB body = player.getBoundingBox();
		Found found = find(player.level(), body.move(movement.x, 0, movement.z), feet + movement.y, highest, holds);

		if (found == null || found.height <= feet + movement.y) {
			return movement;
		}

		Vec3 result = new Vec3(movement.x, found.height - feet, movement.z);
		return result.y <= 0 || player.level().noCollision(player, body.move(result).deflate(1.0E-7)) ? result : movement;
	}

	/** The fluid that a player stands exactly on top of, or null. */
	public static @Nullable FluidState under(Player player) {
		Found found = find(player.level(), player.getBoundingBox(), player.getY() - SAME, player.getY() + SAME, fluid -> true);
		return found == null ? null : found.fluid;
	}

	/**
	 * If any part of the player is in water or lava. Minecraft's own answer is from the last tick, which is too old when a slow
	 * connection sends several movements at once.
	 */
	public static boolean isWet(Player player) {
		AABB body = player.getBoundingBox();

		for (BlockPos pos : BlockPos.betweenClosed(body.deflate(SAME))) {
			FluidState fluid = player.level().getFluidState(pos);

			if (!fluid.isEmpty() && pos.getY() + (double) fluid.getHeight(player.level(), pos) > body.minY + SAME) {
				return true;
			}
		}

		return false;
	}

	/** The highest surface between two heights that touches the body from below. */
	private static @Nullable Found find(Level level, AABB body, double lowest, double highest, Predicate<FluidState> holds) {
		Found best = null;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int x = Mth.floor(body.minX + 1.0E-7); x < Mth.ceil(body.maxX - 1.0E-7); x++) {
			for (int z = Mth.floor(body.minZ + 1.0E-7); z < Mth.ceil(body.maxZ - 1.0E-7); z++) {
				for (int y = Mth.floor(highest); y >= Mth.floor(lowest) - 1; y--) {
					FluidState fluid = level.getFluidState(pos.set(x, y, z));

					if (fluid.isEmpty() || !holds.test(fluid) || level.getFluidState(pos.set(x, y + 1, z)).getType().isSame(fluid.getType())) {
						continue;
					}

					double height = y + (double) fluid.getOwnHeight() + GAP;

					if (height >= lowest && height <= highest && (best == null || height > best.height)) {
						best = new Found(fluid, height);
					}
				}
			}
		}

		return best;
	}
}
