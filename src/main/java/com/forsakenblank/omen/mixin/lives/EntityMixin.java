package com.forsakenblank.omen.mixin.lives;

import com.forsakenblank.omen.lives.LivesService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tripwires and pressure plates do not notice ghosts. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "isIgnoringBlockTriggers", at = @At("RETURN"))
	private boolean omen$ghostsTriggerNothing(boolean ignores) {
		return ignores || LivesService.isGhost((Entity) (Object) this);
	}
}
