package com.forsakenblank.omen.mixin.ironstomach;

import com.forsakenblank.omen.features.Features;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void omen$safeFood(MobEffectInstance effect, @Nullable Entity source, CallbackInfoReturnable<Boolean> callback) {
		if (Features.IRON_STOMACH.stops((LivingEntity) (Object) this, effect)) {
			callback.setReturnValue(false);
		}
	}
}
