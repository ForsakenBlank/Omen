package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chests, barrels and Ender Chests do not count hidden players. So there is no sound, and the lid does not move. */
@Mixin(ContainerOpenersCounter.class)
abstract class ContainerOpenersCounterMixin {
	@Inject(method = "incrementOpeners", at = @At("HEAD"), cancellable = true)
	private void omen$openSilently(LivingEntity user, Level level, BlockPos pos, BlockState state, double range, CallbackInfo callback) {
		if (IdentityService.isHidden(user)) {
			callback.cancel();
		}
	}

	@Inject(method = "decrementOpeners", at = @At("HEAD"), cancellable = true)
	private void omen$closeSilently(LivingEntity user, Level level, BlockPos pos, BlockState state, CallbackInfo callback) {
		if (IdentityService.isHidden(user)) {
			callback.cancel();
		}
	}
}
