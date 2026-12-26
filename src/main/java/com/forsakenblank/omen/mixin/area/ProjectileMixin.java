package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.bubble.BubbleRules;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
	/** Every projectile ends up here before it hits something. When a bubble was in the way, it never got there. */
	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void omen$catch(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> callback) {
		if (BubbleRules.catches((Projectile) (Object) this, hit.getLocation())) {
			// An arrow that goes through several targets stops looking for the next one then.
			callback.setReturnValue(ProjectileDeflection.REVERSE);
		}
	}

	@ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
	private boolean omen$spareSheltered(boolean hits, Entity target) {
		return hits && !BubbleRules.isHarmless((Projectile) (Object) this, target);
	}
}
