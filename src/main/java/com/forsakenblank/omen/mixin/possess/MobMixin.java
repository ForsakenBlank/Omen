package com.forsakenblank.omen.mixin.possess;

import com.forsakenblank.omen.features.possess.PossessService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class MobMixin {
	/** A mob with a player inside does not disappear by itself. This is only an answer, and is not saved with the mob. */
	@ModifyReturnValue(method = "isPersistenceRequired", at = @At("RETURN"))
	private boolean omen$stay(boolean stays) {
		return stays || PossessService.isPossessed((Mob) (Object) this);
	}
}
