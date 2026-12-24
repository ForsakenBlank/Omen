package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.Disguise;
import com.forsakenblank.omen.identity.IdentityService;

import java.util.Objects;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Someone who looks like a mob also sounds like one when they get hurt. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@ModifyReturnValue(method = "getHurtSound", at = @At("RETURN"))
	private SoundEvent omen$hurtSound(SoundEvent sound, DamageSource source) {
		return IdentityService.disguise((Entity) (Object) this) instanceof Disguise.AsMob as ? Objects.requireNonNullElse(as.shape().hurtSound(source), sound) : sound;
	}

	@ModifyReturnValue(method = "getDeathSound", at = @At("RETURN"))
	private SoundEvent omen$deathSound(SoundEvent sound) {
		return IdentityService.disguise((Entity) (Object) this) instanceof Disguise.AsMob as ? Objects.requireNonNullElse(as.shape().deathSound(), sound) : sound;
	}
}
