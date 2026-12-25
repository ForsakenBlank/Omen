package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.recipe.OwnRecipes;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CampfireBlockEntity.class)
abstract class CampfireBlockEntityMixin {
	/** The recipe is only looked up again when something is done. */
	@ModifyExpressionValue(method = "cookTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/server/level/ServerLevel;)Ljava/util/Optional;"))
	private static Optional<RecipeHolder<CampfireCookingRecipe>> omen$countRecipe(Optional<RecipeHolder<CampfireCookingRecipe>> recipe) {
		recipe.ifPresent(OwnRecipes::made);
		return recipe;
	}
}
