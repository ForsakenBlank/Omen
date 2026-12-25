package com.forsakenblank.omen.log;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Where and how far back to look in the block logs.
 *
 * @param since in milliseconds. Nothing older than this
 */
public record LogArea(ResourceKey<Level> world, BoundingBox box, long since) {
	private static final int DEEPEST = -100000;
	private static final int HIGHEST = 100000;

	/** Everything above and below too, because changes are rarely all at the same height. */
	public static LogArea around(ResourceKey<Level> world, BlockPos middle, int radius, long since) {
		return new LogArea(world, new BoundingBox(middle.getX() - radius, DEEPEST, middle.getZ() - radius, middle.getX() + radius, HIGHEST, middle.getZ() + radius), since);
	}

	boolean contains(BlockPos pos) {
		return this.box.isInside(pos);
	}
}
