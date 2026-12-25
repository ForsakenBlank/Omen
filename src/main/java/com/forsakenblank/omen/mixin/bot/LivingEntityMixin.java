package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bots do not wander off to another world. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
	private void omen$noPortals(boolean asPassenger, CallbackInfoReturnable<Boolean> callback) {
		if (BotService.isBot((LivingEntity) (Object) this)) {
			callback.setReturnValue(false);
		}
	}
}
