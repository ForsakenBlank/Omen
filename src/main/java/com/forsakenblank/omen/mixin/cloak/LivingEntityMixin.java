package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** Mobs do not look at, follow or attack hidden players. The ones that did stop by themselves. */
	@ModifyReturnValue(method = "canBeSeenByAnyone", at = @At("RETURN"))
	private boolean omen$cannotBeSeen(boolean seen) {
		return seen && !IdentityService.isHidden((Entity) (Object) this);
	}

	/** Nobody bumps into hidden players, and they push nobody away. */
	@ModifyReturnValue(method = "isPushable", at = @At("RETURN"))
	private boolean omen$cannotBePushed(boolean pushable) {
		return pushable && !IdentityService.isHidden((Entity) (Object) this);
	}

	@Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
	private void omen$pushNobody(CallbackInfo callback) {
		if (IdentityService.isHidden((Entity) (Object) this)) {
			callback.cancel();
		}
	}
}
