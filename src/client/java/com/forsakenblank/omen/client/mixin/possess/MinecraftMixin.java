package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inside of a mob, clicks are what the mob does. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void omen$attack(CallbackInfoReturnable<Boolean> callback) {
		if (MobSteering.isInside()) {
			MobSteering.attack();
			callback.setReturnValue(true);
		}
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void omen$use(CallbackInfo callback) {
		if (MobSteering.isInside()) {
			MobSteering.use();
			callback.cancel();
		}
	}

	@Inject(method = {"continueAttack", "pickBlock"}, at = @At("HEAD"), cancellable = true)
	private void omen$nothing(CallbackInfo callback) {
		if (MobSteering.isInside()) {
			callback.cancel();
		}
	}
}
