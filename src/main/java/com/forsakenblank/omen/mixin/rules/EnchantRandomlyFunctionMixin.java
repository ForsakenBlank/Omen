package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.EnchantmentCaps;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantRandomlyFunction.class)
abstract class EnchantRandomlyFunctionMixin {
	/** Loot gets another enchantment instead of a banned one. */
	@ModifyExpressionValue(method = "run", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"))
	private List<Holder<Enchantment>> omen$leaveOutBanned(List<Holder<Enchantment>> enchantments) {
		return EnchantmentCaps.withoutBanned(enchantments);
	}
}
