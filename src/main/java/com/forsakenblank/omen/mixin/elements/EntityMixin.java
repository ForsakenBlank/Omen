package com.forsakenblank.omen.mixin.elements;

import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.elements.Element;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players with Fire are like mobs from the Nether: fire and lava do not hurt them, and they do not keep burning. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "fireImmune", at = @At("RETURN"))
	private boolean omen$fire(boolean immune) {
		return immune || Features.ELEMENTAL_AFFINITY.has((Entity) (Object) this, Element.FIRE);
	}
}
