package com.forsakenblank.omen.client.mixin.movement;

import com.forsakenblank.omen.client.movement.ClientMovement;

import net.minecraft.client.player.LocalPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the player at this computer the way Omen allows. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void omen$beforeInput(CallbackInfo callback) {
		ClientMovement.beforeInput((LocalPlayer) (Object) this);
	}

	@Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V"))
	private void omen$beforeMoving(CallbackInfo callback) {
		ClientMovement.beforeMoving((LocalPlayer) (Object) this);
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void omen$afterMoving(CallbackInfo callback) {
		ClientMovement.afterMoving((LocalPlayer) (Object) this);
	}
}
