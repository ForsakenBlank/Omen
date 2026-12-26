package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.bubble.BubbleRules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBolt.class)
abstract class LightningBoltMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;thunderHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LightningBolt;)V"))
	private void omen$shelter(Entity victim, ServerLevel level, LightningBolt bolt, Operation<Void> original) {
		if (!BubbleRules.stopsLightning(bolt, victim)) {
			original.call(victim, level, bolt);
		}
	}

	@Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
	private void omen$noFire(CallbackInfo callback) {
		if (BubbleRules.isInside((Entity) (Object) this)) {
			callback.cancel();
		}
	}
}
