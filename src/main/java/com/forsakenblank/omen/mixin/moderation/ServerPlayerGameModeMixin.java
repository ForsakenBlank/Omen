package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
	@Shadow
	@Final
	protected ServerPlayer player;

	/** Bookshelves, jukeboxes, pots and shelves take items without a screen. */
	@WrapMethod(method = "useItemOn")
	private InteractionResult omen$logItems(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
		List<BlockWatcher.Contents> before = level instanceof ServerLevel world ? BlockWatcher.beforeUse(user, world, hit.getBlockPos()) : null;
		InteractionResult result = original.call(user, level, stack, hand, hit);

		if (before != null) {
			BlockWatcher.afterUse(user, before);
		}

		return result;
	}

	@ModifyExpressionValue(method = "handleBlockBreakAction", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isWithinBlockInteractionRange(Lnet/minecraft/core/BlockPos;D)Z"))
	private boolean omen$watchReach(boolean allowed, @Local(argsOnly = true) BlockPos pos) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.flags.touched(this.player, pos);
		}

		return allowed;
	}
}
