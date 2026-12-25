package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.rules.RecipeRules;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StonecutterMenu.class)
abstract class StonecutterMenuMixin {
	@Shadow
	@Final
	public Container container;
	@Shadow
	@Final
	private Level level;

	/**
	 * The list only looks at the type of an item, and has to be the same as on the player's own game. So a recipe that does not
	 * work with this very item makes nothing.
	 */
	@ModifyExpressionValue(method = "setupResultSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/SelectableRecipe;recipe()Ljava/util/Optional;"))
	private Optional<RecipeHolder<StonecutterRecipe>> omen$askRecipe(Optional<RecipeHolder<StonecutterRecipe>> recipe) {
		return RecipeRules.cutting(recipe, this.container.getItem(0), this.level);
	}
}
