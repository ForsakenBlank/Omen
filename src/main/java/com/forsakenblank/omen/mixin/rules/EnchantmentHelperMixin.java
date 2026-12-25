package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.EnchantmentCaps;

import java.util.List;
import java.util.stream.Stream;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The highest levels of enchantments, in the places that everything goes through that enchants an item. */
@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
	/** Enchanting tables, loot, trades and commands. The item still has its old enchantments here. */
	@ModifyExpressionValue(method = "updateEnchantments", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/ItemEnchantments$Mutable;toImmutable()Lnet/minecraft/world/item/enchantment/ItemEnchantments;"))
	private static ItemEnchantments omen$capUpdate(ItemEnchantments enchantments, @Local(argsOnly = true) ItemStack stack) {
		return EnchantmentCaps.limit(EnchantmentHelper.getEnchantmentsForCrafting(stack), enchantments);
	}

	/** Anvils. The item is a copy of the one on the left, which still has its enchantments. */
	@ModifyVariable(method = "setEnchantments", at = @At("HEAD"), argsOnly = true)
	private static ItemEnchantments omen$capSet(ItemEnchantments enchantments, @Local(argsOnly = true) ItemStack stack) {
		return EnchantmentCaps.limit(EnchantmentHelper.getEnchantmentsForCrafting(stack), enchantments);
	}

	@ModifyVariable(method = "getAvailableEnchantmentResults", at = @At("HEAD"), argsOnly = true)
	private static Stream<Holder<Enchantment>> omen$leaveOutBanned(Stream<Holder<Enchantment>> enchantments) {
		return EnchantmentCaps.withoutBanned(enchantments);
	}

	@ModifyReturnValue(method = "getAvailableEnchantmentResults", at = @At("RETURN"))
	private static List<EnchantmentInstance> omen$capResults(List<EnchantmentInstance> results) {
		return EnchantmentCaps.limit(results);
	}
}
