package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.EnchantmentCaps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.item.enchantment.Enchantment;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantCommand.class)
abstract class EnchantCommandMixin {
	@WrapOperation(method = "enchant", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
	private static int omen$useCap(Enchantment enchantment, Operation<Integer> original) {
		return EnchantmentCaps.most(enchantment, original.call(enchantment));
	}
}
