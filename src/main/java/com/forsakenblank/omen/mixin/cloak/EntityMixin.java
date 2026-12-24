package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tripwires and pressure plates do not notice hidden players. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "isIgnoringBlockTriggers", at = @At("RETURN"))
	private boolean omen$ignoreTriggers(boolean ignores) {
		return ignores || IdentityService.isHidden((Entity) (Object) this);
	}
}
