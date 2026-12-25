package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemClicks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Omen items that are used on a block. */
@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
	/** Chests and doors still open, but no block gets to use the item itself, such as a composter or a flower pot. */
	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult omen$keepFromBlock(BlockState state, ItemStack stack, Level level, Player player, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
		return ItemClicks.keepsFromBlock((ServerPlayer) player, state, stack) ? InteractionResult.TRY_WITH_EMPTY_HAND : original.call(state, stack, level, player, hand, hit);
	}

	/** Comes when the block did nothing. */
	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult omen$useOmenItem(ItemStack stack, UseOnContext context, Operation<InteractionResult> original, @Local(argsOnly = true) ServerPlayer player) {
		return ItemClicks.used(player, context.getHand()) ? InteractionResult.FAIL : original.call(stack, context);
	}
}
