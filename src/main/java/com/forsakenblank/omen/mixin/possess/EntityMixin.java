package com.forsakenblank.omen.mixin.possess;

import com.forsakenblank.omen.features.possess.PossessService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob with a player inside is moved by the game of that player, like a horse with a rider. Its AI stands still because of this. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "isClientAuthoritative", at = @At("RETURN"))
	private boolean omen$isSteered(boolean steered) {
		return steered || PossessService.isPossessed((Entity) (Object) this);
	}

	/** It cannot get into a boat, and nobody can get on it. Both would take it away from the player inside. */
	@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
	private void omen$stayApart(Entity vehicle, boolean force, boolean sendEvent, CallbackInfoReturnable<Boolean> callback) {
		if (PossessService.isPossessed((Entity) (Object) this) || PossessService.isPossessed(vehicle)) {
			callback.setReturnValue(false);
		}
	}
}
