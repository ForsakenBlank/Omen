package com.forsakenblank.omen.mixin.combat;

import com.forsakenblank.omen.combat.Combat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The places in a hit where {@link Combat} does something. The priority puts the first one after the event of Fabric at the
 * same place, which can still refuse the hit.
 */
@Mixin(value = LivingEntity.class, priority = 1500)
abstract class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"), argsOnly = true)
	private float omen$raiseDamage(float damage, @Local(argsOnly = true) DamageSource source) {
		return Combat.raise((LivingEntity) (Object) this, source, damage);
	}

	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void omen$measureDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage, Operation<Void> original) {
		float before = victim.getHealth() + victim.getAbsorptionAmount();
		original.call(victim, level, source, damage);
		Combat.dealt(victim, source, before - victim.getHealth() - victim.getAbsorptionAmount());
	}

	@ModifyReturnValue(method = "checkTotemDeathProtection", at = @At("RETURN"))
	private boolean omen$secondWind(boolean saved, @Local(argsOnly = true) DamageSource source) {
		return saved || Combat.survives((LivingEntity) (Object) this, source);
	}
}
