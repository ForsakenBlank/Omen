package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Every change of a block in a finished chunk goes through this. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@Shadow
	@Final
	Level level;

	@WrapMethod(method = "setBlockState")
	private @Nullable BlockState omen$logChange(BlockPos pos, BlockState state, int flags, Operation<BlockState> original) {
		// Before it happens, because what is stored in the block is gone after it.
		BlockWatcher.Pending pending = this.level instanceof ServerLevel ? BlockWatcher.changing((LevelChunk) (Object) this, pos, state) : null;
		BlockState before = original.call(pos, state, flags);

		// Null when nothing changed.
		if (pending != null && before != null && this.level instanceof ServerLevel world) {
			BlockWatcher.changed(world, pos, pending, state);
		}

		return before;
	}
}
