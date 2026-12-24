package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A Warden also notices players by touch and smell, which does not ask if they can be seen. */
@Mixin(Warden.class)
abstract class WardenMixin {
	@ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
	private boolean omen$ignoreHidden(boolean target, @Nullable Entity entity) {
		return target && !IdentityService.isHidden(entity);
	}
}
