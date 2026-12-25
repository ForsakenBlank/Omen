package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RespawnAnchorBlock.class)
abstract class RespawnAnchorBlockMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffCharging(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback) {
		if (stack.is(Items.GLOWSTONE) && state.getValue(RespawnAnchorBlock.CHARGE) < RespawnAnchorBlock.MAX_CHARGES && omen$isOff(player)) {
			callback.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffUse(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback) {
		if (state.getValue(RespawnAnchorBlock.CHARGE) > 0 && omen$isOff(player)) {
			callback.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Unique
	private static boolean omen$isOff(Player user) {
		if (!(user instanceof ServerPlayer player) || !Mechanics.isOff(RuleSettings.ANCHORS)) {
			return false;
		}

		Mechanics.tell(player, RuleSettings.ANCHORS.name());
		Mechanics.undo(player);
		return true;
	}
}
