package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.recipe.OwnRecipes;

import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeManager.class)
abstract class RecipeManagerMixin {
	@Shadow
	private RecipeMap recipes;

	/** Puts the own recipes in before Minecraft works out what to tell players. Also after {@code /reload}, which makes a new manager. */
	@Inject(method = "finalizeRecipeLoading", at = @At("HEAD"))
	private void omen$addOwn(FeatureFlagSet features, CallbackInfo callback) {
		this.recipes = OwnRecipes.join(this.recipes);
	}
}
