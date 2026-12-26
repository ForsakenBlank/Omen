package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.mobcommand.Pack;
import com.forsakenblank.omen.features.smokebomb.SmokeService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A Warden decides by itself who it can attack. */
@Mixin(Warden.class)
abstract class WardenMixin {
	@ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
	private boolean omen$leaveAlone(boolean target, @Nullable Entity entity) {
		return target && !SmokeService.isInside(entity) && !(entity instanceof LivingEntity living && Pack.spares((Entity) (Object) this, living));
	}
}
