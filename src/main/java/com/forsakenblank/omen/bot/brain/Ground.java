package com.forsakenblank.omen.bot.brain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/** Looks at the blocks around a bot: where it can stand, and where it can walk without falling down or getting burned. */
public final class Ground {
	private static final double LOOK_AHEAD = 0.8;
	private static final double STEP = 0.5;
	/** A bit less than half as wide as a player. */
	private static final double SIDE = 0.28;

	private Ground() {
	}

	/** If a block hurts whoever is in it or on it. */
	private static boolean hurts(BlockState state) {
		return state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || state.getFluidState().is(FluidTags.LAVA)
			|| state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.POWDER_SNOW);
	}

	/** If it stands in something that hurts, or on it. */
	static boolean isHot(Entity body) {
		return hurts(body.level().getBlockState(body.blockPosition())) || body.onGround() && hurts(body.level().getBlockState(body.getOnPos()));
	}

	private static boolean isFree(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && !hurts(state);
	}

	/**
	 * If it can go on in this direction without falling deep or getting hurt.
	 *
	 * @param direction of length 1, without a height
	 * @param deepest   how many blocks down is still fine
	 */
	static boolean isSafe(Entity body, Vec3 direction, int deepest) {
		// In the air there is nothing it could do about it.
		if (!body.onGround()) {
			return true;
		}

		Level level = body.level();
		BlockPos.MutableBlockPos pos = BlockPos.containing(body.position().add(direction.scale(LOOK_AHEAD)).add(0, 0.2, 0)).mutable();

		// The blocks that it walks through count too.
		for (int i = 0; i <= deepest; i++) {
			BlockState state = level.getBlockState(pos);

			if (hurts(state)) {
				return false;
			}

			if (!state.getCollisionShape(level, pos).isEmpty() || state.getFluidState().is(FluidTags.WATER)) {
				return true;
			}

			pos.move(Direction.DOWN);
		}

		return false;
	}

	/**
	 * Finds a dry place to stand near this height. Looks from the top down, and never loads a chunk for it.
	 *
	 * @return the middle of the block, on top of what is under it, or null when there is none
	 */
	static @Nullable Vec3 find(Level level, double x, double y, double z, int up, int down) {
		return find(level, x, y, z, up, down, false);
	}

	/** @param swims if the top of water is fine too */
	public static @Nullable Vec3 find(Level level, double x, double y, double z, int up, int down, boolean swims) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + up, z).mutable();

		if (!level.isLoaded(pos)) {
			return null;
		}

		boolean headFree = isFree(level, pos.above());

		for (int i = 0; i <= up + down; i++) {
			boolean feetFree = isFree(level, pos);

			if (level.getFluidState(pos).is(FluidTags.WATER)) {
				return swims && feetFree && headFree ? new Vec3(pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5) : null;
			}

			if (feetFree && headFree) {
				BlockPos below = pos.below();
				BlockState floor = level.getBlockState(below);
				VoxelShape shape = floor.getCollisionShape(level, below);

				if (!shape.isEmpty() && !hurts(floor)) {
					Vec3 place = new Vec3(pos.getX() + 0.5, below.getY() + shape.max(Direction.Axis.Y), pos.getZ() + 0.5);
					return isRoomy(level, place) ? place : null;
				}
			}

			headFree = feetFree;
			pos.move(Direction.DOWN);
		}

		return null;
	}

	/** If a player fits here, and may be here. */
	static boolean isRoomy(Level level, Vec3 feet) {
		return level.getWorldBorder().isWithinBounds(feet.x, feet.z)
			&& level.noBlockCollision(null, EntityType.PLAYER.getDimensions().makeBoundingBox(feet).deflate(1.0E-5));
	}

	/** If someone can walk from one place to another in a straight line, on the same height. */
	static boolean isClear(Level level, Vec3 from, Vec3 to) {
		Vec3 way = new Vec3(to.x - from.x, 0, to.z - from.z);
		double length = way.length();

		if (Math.abs(to.y - from.y) > 0.6 || length < 0.01) {
			return length < 0.01;
		}

		Vec3 ahead = way.scale(1 / length);
		Vec3 side = new Vec3(ahead.z, 0, -ahead.x).scale(SIDE);
		return isClear(level, from.add(side), ahead, length) && isClear(level, from.subtract(side), ahead, length);
	}

	private static boolean isClear(Level level, Vec3 from, Vec3 ahead, double length) {
		BlockPos last = null;

		for (double way = 0; way <= length; way += STEP) {
			BlockPos feet = BlockPos.containing(from.x + ahead.x * way, from.y + 0.1, from.z + ahead.z * way);

			if (feet.equals(last)) {
				continue;
			}

			last = feet;
			BlockPos below = feet.below();
			BlockState floor = level.getBlockState(below);

			if (!isFree(level, feet) || !isFree(level, feet.above()) || hurts(floor) || floor.getCollisionShape(level, below).isEmpty()) {
				return false;
			}
		}

		return true;
	}

	/** If no block is between two places. */
	public static boolean isVisible(Level level, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	/** If someone who gets here falls deep or gets hurt. Looks at the place itself, and at what is below it. */
	static boolean isDrop(Level level, Vec3 place, int deepest) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(place.x, place.y + 0.2, place.z).mutable();

		if (!level.isLoaded(pos)) {
			return false;
		}

		for (int i = 0; i <= deepest; i++) {
			BlockState state = level.getBlockState(pos);

			if (hurts(state)) {
				return true;
			}

			if (!state.getCollisionShape(level, pos).isEmpty() || state.getFluidState().is(FluidTags.WATER)) {
				return false;
			}

			pos.move(Direction.DOWN);
		}

		return true;
	}

	/** How many blocks it is down to the ground or to water. Gives {@code most} when that is further. */
	static double depth(Level level, Vec3 from, double most) {
		HitResult hit = level.clip(new ClipContext(from, from.add(0, -most, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS ? most : from.y - hit.getLocation().y;
	}
}
