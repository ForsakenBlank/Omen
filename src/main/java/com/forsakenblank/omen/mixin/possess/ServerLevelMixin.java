package com.forsakenblank.omen.mixin.possess;

import com.forsakenblank.omen.features.possess.PossessService;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	/** Tells apart what pushes a possessed mob from outside, and what it does to its own speed. */
	@WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
	private void omen$tickPossessed(Entity entity, Operation<Void> original) {
		if (PossessService.isPossessed(entity)) {
			PossessService.tick(entity, () -> original.call(entity));
		} else {
			original.call(entity);
		}
	}
}
