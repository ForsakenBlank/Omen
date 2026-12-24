package com.forsakenblank.omen.mixin.hearts;

import com.forsakenblank.omen.features.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Remembers the saved health of a player, because the hearts of the Health trait are not there yet while loading. */
@Mixin(LivingEntity.class)
abstract class PlayerLoadMixin {
	@WrapOperation(method = "readAdditionalSaveData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
	private void omen$rememberHealth(LivingEntity entity, float health, Operation<Void> original) {
		if (entity instanceof ServerPlayer player) {
			Features.HEALTH.loaded(player, health);
		}

		original.call(entity, health);
	}
}
