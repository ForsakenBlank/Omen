package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.TamableAnimal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pets do not lead others to a hidden owner. Works the same as for owners in spectator mode. */
@Mixin(TamableAnimal.class)
abstract class TamableAnimalMixin {
	@ModifyReturnValue(method = "unableToMoveToOwner", at = @At("RETURN"))
	private boolean omen$loseOwner(boolean unable) {
		return unable || IdentityService.anyoneCloaked() && IdentityService.isHidden(((TamableAnimal) (Object) this).getOwner());
	}
}
