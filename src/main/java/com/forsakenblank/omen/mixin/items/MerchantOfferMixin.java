package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantOffer.class)
abstract class MerchantOfferMixin {
	/** Picking a trade puts items in without asking the slots. */
	@Inject(method = "satisfiedBy", at = @At("HEAD"), cancellable = true)
	private void omen$refuse(ItemStack first, ItemStack second, CallbackInfoReturnable<Boolean> callback) {
		if (ItemRules.isOmenItem(first) || ItemRules.isOmenItem(second)) {
			callback.setReturnValue(false);
		}
	}
}
