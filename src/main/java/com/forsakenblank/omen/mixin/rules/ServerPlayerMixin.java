package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.DimensionLocks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@ModifyReturnValue(method = "findRespawnPositionAndUseSpawnBlock", at = @At("RETURN"))
	private TeleportTransition omen$lockDimensions(TeleportTransition wanted) {
		return DimensionLocks.respawn((ServerPlayer) (Object) this, wanted);
	}
}
