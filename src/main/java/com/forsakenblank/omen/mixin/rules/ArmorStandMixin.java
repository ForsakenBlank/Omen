package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.ItemLimits;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorStand.class)
abstract class ArmorStandMixin {
	/** Puts what it wears right into the hand of the player. */
	@Inject(method = "swapItem", at = @At("HEAD"), cancellable = true)
	private void omen$limitTaking(Player player, EquipmentSlot slot, ItemStack held, InteractionHand hand, CallbackInfoReturnable<Boolean> callback) {
		ItemStack worn = ((ArmorStand) (Object) this).getItemBySlot(slot);

		if (player instanceof ServerPlayer limited && !worn.isEmpty() && held.getCount() <= 1 && !ItemLimits.fitsAll(limited, List.of(worn), List.of(held))) {
			callback.setReturnValue(false);
		}
	}
}
