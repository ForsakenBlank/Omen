package com.forsakenblank.omen.storage;

import com.forsakenblank.omen.Omen;

import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

import org.jspecify.annotations.Nullable;

/** Copies what is stored in a block, such as the items of a chest or the text of a sign. */
public final class BlockData {
	private BlockData() {
	}

	/** Everything that is stored in a block, or null when that is nothing. */
	public static @Nullable CompoundTag of(BlockEntity block) {
		CompoundTag data = block.saveWithoutMetadata(Objects.requireNonNull(block.getLevel()).registryAccess());

		if (data.getCompoundOrEmpty("components").isEmpty()) {
			data.remove("components");
		}

		// Its own copy, because it can share parts with the block.
		return data.isEmpty() ? null : data.copy();
	}

	/** Puts it in the block that is there now. Does nothing when that cannot hold anything. */
	public static void put(ServerLevel level, BlockPos pos, CompoundTag data) {
		BlockEntity block = level.getBlockEntity(pos);

		if (block == null) {
			return;
		}

		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(block.problemPath(), Omen.LOGGER)) {
			block.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), data.copy()));
		}

		block.setChanged();
		BlockState state = level.getBlockState(pos);
		level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
	}
}
