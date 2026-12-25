package com.forsakenblank.omen.mixin.lives;

import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.moderation.FreezeService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mobs leave ghosts and frozen players alone, and nobody can push them. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyReturnValue(method = "canBeSeenByAnyone", at = @At("RETURN"))
	private boolean omen$ghostsAreNotSeen(boolean seen) {
		return seen && !LivesService.isGhost((Entity) (Object) this) && !FreezeService.isFrozen((Entity) (Object) this);
	}

	@ModifyReturnValue(method = "isPushable", at = @At("RETURN"))
	private boolean omen$ghostsAreNotPushed(boolean pushable) {
		return pushable && !LivesService.isGhost((Entity) (Object) this) && !FreezeService.isFrozen((Entity) (Object) this);
	}
}
