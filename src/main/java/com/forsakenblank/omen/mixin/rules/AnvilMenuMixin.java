package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.EnchantmentCaps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin {
	/** Lets two of the same level go above the normal highest one. */
	@WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
	private int omen$useCap(Enchantment enchantment, Operation<Integer> original) {
		return EnchantmentCaps.mostInAnvil(enchantment, original.call(enchantment));
	}
}
