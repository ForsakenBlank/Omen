package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.items.recipe.OwnRecipes;
import com.forsakenblank.omen.rules.tracking.ItemTracker;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrafterBlock.class)
abstract class CrafterBlockMixin {
	/** Own recipes with a limit count here too. A mace or super weapon counts before it leaves the crafter, so that two crafters in the same moment cannot both make the last one. */
	@ModifyExpressionValue(method = "dispenseFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack omen$count(ItemStack result, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos, @Local RecipeHolder<CraftingRecipe> recipe) {
		ItemTracker.crafted(level, pos, result);

		if (!result.isEmpty()) {
			OwnRecipes.made(recipe);
		}

		return result;
	}
}
