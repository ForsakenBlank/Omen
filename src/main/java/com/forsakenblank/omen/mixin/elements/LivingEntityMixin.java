package com.forsakenblank.omen.mixin.elements;

import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.elements.Element;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players with Water do not run out of air. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyReturnValue(method = "canBreatheUnderwater", at = @At("RETURN"))
	private boolean omen$water(boolean breathes) {
		return breathes || Features.ELEMENTAL_AFFINITY.has((Entity) (Object) this, Element.WATER);
	}
}
