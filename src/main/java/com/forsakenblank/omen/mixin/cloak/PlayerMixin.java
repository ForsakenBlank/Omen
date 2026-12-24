package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Containers count again now and then who has them open. That must not find hidden players either. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@ModifyReturnValue(method = "hasContainerOpen(Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter;Lnet/minecraft/core/BlockPos;)Z", at = @At("RETURN"))
	private boolean omen$hasNothingOpen(boolean open) {
		return open && !IdentityService.isHidden((Entity) (Object) this);
	}
}
