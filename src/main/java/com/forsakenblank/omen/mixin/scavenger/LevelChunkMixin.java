package com.forsakenblank.omen.mixin.scavenger;

import com.forsakenblank.omen.features.scavenger.PlacedOres;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every change of a block in a finished chunk goes through this. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@Shadow
	@Final
	Level level;

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void omen$rememberOre(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> callback) {
		BlockState before = callback.getReturnValue();

		// Null when nothing changed.
		if (before != null && !this.level.isClientSide()) {
			PlacedOres.changed((LevelChunk) (Object) this, pos, before, state);
		}
	}
}
