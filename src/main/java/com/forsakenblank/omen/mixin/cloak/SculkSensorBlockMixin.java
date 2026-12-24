package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.Quiet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Standing on a sensor does not go through the usual vibrations. */
@Mixin(SculkSensorBlock.class)
abstract class SculkSensorBlockMixin {
	@Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
	private void omen$stepSilently(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo callback) {
		if (!level.isClientSide() && Quiet.hidesVibration(entity)) {
			callback.cancel();
		}
	}
}
