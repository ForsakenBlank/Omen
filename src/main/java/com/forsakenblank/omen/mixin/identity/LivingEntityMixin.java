package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.IdentityService;

import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.waypoints.WaypointTransmitter;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps players off the locator bar of everyone who should not know where they are. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "makeWaypointConnectionWith", at = @At("HEAD"), cancellable = true)
	private void omen$hideLocation(ServerPlayer viewer, CallbackInfoReturnable<Optional<WaypointTransmitter.Connection>> callback) {
		IdentityService identity = (Object) this instanceof ServerPlayer ? IdentityService.get() : null;

		if (identity != null && identity.hidesLocation(viewer, (ServerPlayer) (Object) this)) {
			callback.setReturnValue(Optional.empty());
		}
	}
}
