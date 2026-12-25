package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingStandBlockEntityMixin {
	/** Hoppers. */
	@ModifyReturnValue(method = "canPlaceItem", at = @At("RETURN"))
	private boolean omen$refuse(boolean fits, @Local(argsOnly = true) ItemStack stack) {
		return fits && !ItemRules.isOmenItem(stack);
	}
}
