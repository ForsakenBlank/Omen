package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.maces.Maces;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CrafterBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrafterBlock.class)
abstract class CrafterBlockMixin {
	/** The mace counts before it leaves the crafter, so that two crafters in the same moment cannot both make the last one. */
	@ModifyExpressionValue(method = "dispenseFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack omen$countMaces(ItemStack result, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
		Maces.crafted(level, pos, result);
		return result;
	}
}
