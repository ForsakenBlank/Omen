package com.forsakenblank.omen.mixin.silentstep;

import com.forsakenblank.omen.features.silentstep.SilentStep;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Landing makes a sound of the player, a sound of the block, and dust. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@WrapWithCondition(method = "causeFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
	private boolean omen$landSilently(LivingEntity entity, SoundEvent sound, float volume, float pitch) {
		return !SilentStep.hidesLanding((Entity) (Object) this);
	}

	@WrapWithCondition(method = "causeFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;playBlockFallSound()V"))
	private boolean omen$landSoftly(LivingEntity entity) {
		return !SilentStep.hidesLanding((Entity) (Object) this);
	}

	@WrapWithCondition(method = "checkFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
	private boolean omen$landClean(ServerLevel level, ParticleOptions particle, double x, double y, double z, int count, double spreadX, double spreadY, double spreadZ, double speed) {
		return !SilentStep.hidesLanding((Entity) (Object) this);
	}
}
