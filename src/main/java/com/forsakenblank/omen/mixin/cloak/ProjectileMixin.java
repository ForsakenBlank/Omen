package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.features.cloak.Cloak;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Arrows of other players fly through someone they cannot hit. Bouncing off would show where that player is. */
@Mixin(Projectile.class)
abstract class ProjectileMixin {
	@ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
	private boolean omen$flyThrough(boolean hits, Entity target) {
		return hits && !Cloak.isUntouchable(target, () -> ((Projectile) (Object) this).getOwner());
	}
}
