package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.RecipeRules;

import java.util.stream.Stream;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Everything that makes items looks for its recipe here. */
@Mixin(RecipeManager.class)
abstract class RecipeManagerMixin {
	/** Another recipe for the same items still works. */
	@ModifyExpressionValue(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/RecipeMap;getRecipesFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/stream/Stream;"))
	private Stream<RecipeHolder<?>> omen$leaveOut(Stream<RecipeHolder<?>> recipes) {
		return recipes.filter(RecipeRules::allows);
	}

	/** The recipe that was used last, or that was picked in the recipe book. */
	@ModifyVariable(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
		at = @At("HEAD"), argsOnly = true)
	private @Nullable RecipeHolder<?> omen$leaveOutLast(@Nullable RecipeHolder<?> last) {
		return last != null && RecipeRules.allows(last) ? last : null;
	}

	@ModifyReturnValue(method = {"stonecutterRecipes", "getSynchronizedStonecutterRecipes"}, at = @At("RETURN"))
	private SelectableRecipe.SingleInputSet<StonecutterRecipe> omen$leaveOutStonecutting(SelectableRecipe.SingleInputSet<StonecutterRecipe> recipes) {
		return RecipeRules.stonecutting(recipes);
	}
}
