package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;

import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.alchemy.PotionContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Arrow.class)
abstract class ArrowMixin {
	@WrapWithCondition(method = "doPostHurtEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;F)V"))
	private boolean omen$switchOffPotion(PotionContents potion, Consumer<MobEffectInstance> give, float duration) {
		return !Mechanics.isOff(potion);
	}
}
