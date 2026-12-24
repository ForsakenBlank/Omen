package com.forsakenblank.omen.features.scavenger;

import com.forsakenblank.omen.Omen;

import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Remembers which ores did not come from the world itself. The world makes its ores before a chunk is finished, so every ore
 * that appears later was placed by a player, pushed by a piston or made by a command. Saved in the chunk, so that it always
 * fits the blocks in there, also after a crash.
 */
public final class PlacedOres {
	private static final AttachmentType<LongSet> PLACED = AttachmentRegistry.createPersistent(Omen.id("placed_ores"),
		Codec.LONG_STREAM.xmap(LongOpenHashSet::toSet, LongCollection::longStream));

	private PlacedOres() {
	}

	/** Has to run while the game starts, before any chunk is loaded. */
	static void register() {
	}

	static boolean isOre(BlockState state) {
		return state.is(ConventionalBlockTags.ORES);
	}

	static boolean isPlaced(Level level, BlockPos pos) {
		LongSet placed = level.getChunkAt(pos).getAttached(PLACED);
		return placed != null && placed.contains(pos.asLong());
	}

	/** A block in a finished chunk changed. */
	public static void changed(LevelChunk chunk, BlockPos pos, BlockState before, BlockState after) {
		// The same ore only started or stopped glowing.
		if (before.is(after.getBlock())) {
			return;
		}

		LongSet placed = chunk.getAttached(PLACED);

		if (isOre(after)) {
			if (placed == null) {
				placed = new LongOpenHashSet();
				chunk.setAttached(PLACED, placed);
			}

			placed.add(pos.asLong());
			chunk.markUnsaved();
		} else if (placed != null && placed.remove(pos.asLong())) {
			if (placed.isEmpty()) {
				chunk.removeAttached(PLACED);
			}

			chunk.markUnsaved();
		}
	}
}
