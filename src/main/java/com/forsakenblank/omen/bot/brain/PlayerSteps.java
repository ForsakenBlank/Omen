package com.forsakenblank.omen.bot.brain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

import org.jspecify.annotations.Nullable;

/** The steps that a player can take from a place. Mobs cannot climb ladders, dive or jump over gaps, so this adds all of that. */
final class PlayerSteps extends WalkNodeEvaluator {
	/** How many blocks wide a gap can be. */
	private static final int WIDEST_GAP = 2;

	PlayerSteps() {
		this.setCanFloat(true);
		this.setCanPassDoors(true);
		this.setCanOpenDoors(true);
	}

	/** Holding on to a ladder is as good as standing on something. */
	@Override
	public PathType getPathType(PathfindingContext context, int x, int y, int z) {
		PathType type = super.getPathType(context, x, y, z);
		return type == PathType.OPEN && this.isClimbable(context, x, y, z) ? PathType.WALKABLE : type;
	}

	private boolean isClimbable(PathfindingContext context, int x, int y, int z) {
		return context.getBlockState(new BlockPos(x, y, z)).is(BlockTags.CLIMBABLE);
	}

	private boolean isClimbable(int x, int y, int z) {
		return this.isClimbable(this.currentContext, x, y, z);
	}

	@Override
	public Node getStart() {
		BlockPos pos = this.mob.blockPosition();
		// Otherwise it would start at the bottom of the ladder.
		return !this.mob.onGround() && this.isClimbable(pos.getX(), pos.getY(), pos.getZ()) ? this.getStartNode(pos) : super.getStart();
	}

	@Override
	public int getNeighbors(Node[] neighbors, Node node) {
		int count = super.getNeighbors(neighbors, node);
		boolean wet = node.type == PathType.WATER;
		boolean climbs = this.isClimbable(node.x, node.y, node.z);

		if (climbs || wet) {
			count = this.addVertical(neighbors, count, node, 1, wet && !climbs);
		}

		BlockState below = this.currentContext.getBlockState(new BlockPos(node.x, node.y - 1, node.z));

		// Going down inside of scaffolding needs sneaking, and there is always a way around it.
		if (wet || below.is(BlockTags.CLIMBABLE) && !below.is(Blocks.SCAFFOLDING)) {
			count = this.addVertical(neighbors, count, node, -1, wet && !below.is(BlockTags.CLIMBABLE));
		}

		if (!wet && !climbs) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				Node landing = this.findLanding(node, direction);

				if (landing != null && !landing.closed && count < neighbors.length) {
					neighbors[count++] = landing;
				}
			}
		}

		return count;
	}

	/** @param swims if it can only go on in water */
	private int addVertical(Node[] neighbors, int count, Node node, int step, boolean swims) {
		PathType type = this.getCachedPathType(node.x, node.y + step, node.z);
		float cost = this.mob.getPathfindingMalus(type);

		if (cost < 0 || swims && type != PathType.WATER || count >= neighbors.length) {
			return count;
		}

		Node next = this.getNode(node.x, node.y + step, node.z);

		if (next.closed) {
			return count;
		}

		next.type = type;
		next.costMalus = Math.max(next.costMalus, cost);
		neighbors[count] = next;
		return count + 1;
	}

	/** The other side of a gap that can be jumped over, or null. */
	private @Nullable Node findLanding(Node node, Direction direction) {
		// The head needs room for the jump.
		if (!this.isAir(node.x, node.y + 2, node.z)) {
			return null;
		}

		for (int gap = 1; gap <= WIDEST_GAP; gap++) {
			int x = node.x + direction.getStepX() * gap;
			int z = node.z + direction.getStepZ() * gap;

			// Where it can simply walk down a step, there is nothing to jump over.
			if (!this.isAir(x, node.y, z) || !this.isAir(x, node.y + 1, z) || !this.isAir(x, node.y + 2, z) || !this.isAir(x, node.y - 1, z)) {
				return null;
			}

			int landX = x + direction.getStepX();
			int landZ = z + direction.getStepZ();

			for (int down = 0; down <= 1; down++) {
				PathType type = this.getCachedPathType(landX, node.y - down, landZ);

				if (type == PathType.WALKABLE && this.isAir(landX, node.y - down + 2, landZ)) {
					Node landing = this.getNode(landX, node.y - down, landZ);
					landing.type = type;
					landing.costMalus = Math.max(landing.costMalus, this.mob.getPathfindingMalus(type));
					return landing;
				}
			}
		}

		return null;
	}

	private boolean isAir(int x, int y, int z) {
		return this.currentContext.getPathTypeFromState(x, y, z) == PathType.OPEN;
	}
}
