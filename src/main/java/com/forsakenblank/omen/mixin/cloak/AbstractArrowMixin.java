package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arrows of hidden players are hidden while they fly, and are there for everyone once they are stuck in something. */
@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
	@Inject(method = "setInGround", at = @At("TAIL"))
	private void omen$showLanded(boolean inGround, CallbackInfo callback) {
		Entity arrow = (Entity) (Object) this;
		IdentityService identity = arrow.level().isClientSide() ? null : IdentityService.get();

		if (identity != null && IdentityService.anyoneCloaked()) {
			identity.refreshTracking(arrow);
		}
	}
}
