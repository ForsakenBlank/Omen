package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.features.spectate.SpectateService;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** The effects of someone who watches another player wait until they are back. */
	@Inject(method = "tickEffects", at = @At("HEAD"), cancellable = true)
	private void omen$keepEffects(CallbackInfo callback) {
		if (SpectateService.isWatching((Entity) (Object) this)) {
			callback.cancel();
		}
	}
}
