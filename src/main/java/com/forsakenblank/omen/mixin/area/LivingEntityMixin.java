package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.mobcommand.Pack;
import com.forsakenblank.omen.features.smokebomb.SmokeService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** Mobs do not find players inside of smoke, and lose the ones who go in. */
	@ModifyReturnValue(method = "canBeSeenByAnyone", at = @At("RETURN"))
	private boolean omen$hideInSmoke(boolean seen) {
		return seen && !SmokeService.isInside((Entity) (Object) this);
	}

	/** Mobs that follow a player leave that player, their team and each other alone. */
	@ModifyReturnValue(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
	private boolean omen$obey(boolean attacks, LivingEntity target) {
		return attacks && !Pack.spares((Entity) (Object) this, target);
	}
}
