package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.ArenaRules;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
	@ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
	private List<BlockPos> omen$protectArenas(List<BlockPos> blocks) {
		ServerExplosion explosion = (ServerExplosion) (Object) this;
		return ArenaRules.spare(explosion.level(), blocks, explosion.getIndirectSourceEntity());
	}
}
