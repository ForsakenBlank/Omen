package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EndCrystal.class)
abstract class EndCrystalMixin {
	/** Only the ones that the world made have a bottom. */
	@WrapWithCondition(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
	private boolean omen$switchOffExplosion(ServerLevel level, @Nullable Entity cause, @Nullable DamageSource source, @Nullable ExplosionDamageCalculator calculator,
		double x, double y, double z, float strength, boolean fire, Level.ExplosionInteraction interaction) {
		return ((EndCrystal) (Object) this).showsBottom() || !Mechanics.isOff(RuleSettings.CRYSTALS);
	}
}
