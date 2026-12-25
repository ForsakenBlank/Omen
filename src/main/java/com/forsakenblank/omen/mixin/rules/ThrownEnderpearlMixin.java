package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownEnderpearl.class)
abstract class ThrownEnderpearlMixin {
	/** For pearls that were thrown before they were switched off. */
	@Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffPearls(HitResult hit, CallbackInfo callback) {
		if (Mechanics.isOff(RuleSettings.PEARLS)) {
			((ThrownEnderpearl) (Object) this).discard();
			callback.cancel();
		}
	}
}
