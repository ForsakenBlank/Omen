package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.Arenas;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** Minecraft asks this for buckets, paintings and everything else that does not go through using an item on a block. */
	@ModifyReturnValue(method = "mayUseItemAt", at = @At("RETURN"))
	private boolean omen$protectArenas(boolean allowed, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) Direction side) {
		Player player = (Player) (Object) this;
		return allowed && !Arenas.refusesBuilding(player, pos) && !Arenas.refusesBuilding(player, pos.relative(side.getOpposite()));
	}
}
