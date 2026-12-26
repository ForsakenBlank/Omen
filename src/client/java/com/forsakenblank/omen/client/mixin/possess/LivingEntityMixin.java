package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The keys of the player take the place of the AI of the mob that they are inside of. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "applyInput", at = @At("TAIL"))
	private void omen$steer(CallbackInfo callback) {
		MobSteering.steer((LivingEntity) (Object) this);
	}

	@WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"))
	private void omen$glide(LivingEntity mob, Vec3 input, Operation<Void> original) {
		if (!MobSteering.glide(mob)) {
			original.call(mob, input);
		}
	}
}
