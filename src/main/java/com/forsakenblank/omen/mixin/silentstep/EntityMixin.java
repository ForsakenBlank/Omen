package com.forsakenblank.omen.mixin.silentstep;

import com.forsakenblank.omen.features.silentstep.SilentStep;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On the server this is what others hear. With Omen on their own game, players do not hear their own steps either. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "walkingStepSound", at = @At("HEAD"), cancellable = true)
	private void omen$stepSilently(BlockPos pos, BlockState state, CallbackInfo callback) {
		if (SilentStep.hidesSteps((Entity) (Object) this)) {
			callback.cancel();
		}
	}

	@ModifyReturnValue(method = "canSpawnSprintParticle", at = @At("RETURN"))
	private boolean omen$sprintClean(boolean particles) {
		return particles && !SilentStep.hidesSprinting((Entity) (Object) this);
	}
}
