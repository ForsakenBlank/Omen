package com.forsakenblank.omen.features.possess;

import com.forsakenblank.omen.bot.brain.Ground;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Finds the place where someone comes out of a mob. Mobs can be in places where a player would fall down, burn or not fit, so
 * it looks for the ground, near the mob first and then far below it.
 */
final class Landing {
	/** How many blocks to the side it looks. */
	private static final int NEAR = 3;
	private static final int UP = 2;
	private static final int DOWN = 4;
	/** In steps, for the places far below. */
	private static final int FAR = 2;
	private static final int FAR_STEP = 4;
	private static final double EDGE = 1.0E-5;

	private Landing() {
	}

	/**
	 * Null when there is no good place, such as over the void.
	 *
	 * @param size how large the player is, which can be more than usual
	 */
	static @Nullable Vec3 find(ServerLevel level, Vec3 from, EntityDimensions size) {
		Vec3 near = find(level, from, size, NEAR, 1, DOWN);
		return near == null ? find(level, from, size, FAR, FAR_STEP, (int) Math.max(DOWN, from.y - level.getMinY())) : near;
	}

	/** Goes around the place, from close to far away. */
	private static @Nullable Vec3 find(ServerLevel level, Vec3 from, EntityDimensions size, int reach, int step, int down) {
		Vec3 eyes = from.add(0, 0.5, 0);
		List<Vec3> columns = new ArrayList<>();

		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				columns.add(from.add(x * step, 0, z * step));
			}
		}

		columns.sort(Comparator.comparingDouble(column -> column.distanceToSqr(from)));

		for (Vec3 column : columns) {
			Vec3 found = Ground.find(level, column.x, column.y, column.z, UP, down, true);

			// Not through a wall, and not into a portal, which would take them to another world right after that.
			if (found != null && Ground.isVisible(level, eyes, found.add(0, 1, 0)) && level.noBlockCollision(null, size.makeBoundingBox(found).deflate(EDGE)) && !level.getBlockState(BlockPos.containing(found)).is(BlockTags.PORTALS)) {
				return found;
			}
		}

		return null;
	}
}
