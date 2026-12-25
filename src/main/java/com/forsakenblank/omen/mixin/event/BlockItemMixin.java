package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.Arenas;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	/** Around the call and not in the method, because beds and doors have their own. */
	@WrapOperation(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean omen$protectArenas(BlockItem item, BlockPlaceContext context, BlockState state, Operation<Boolean> original) {
		if (context.getPlayer() instanceof ServerPlayer player && Arenas.refusesBuilding(player, context.getClickedPos())) {
			// Their game used up the block already.
			player.containerMenu.sendAllDataToRemote();
			return false;
		}

		return original.call(item, context, state);
	}
}
