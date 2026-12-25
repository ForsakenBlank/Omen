package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.RecipeRules;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin {
	@Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
	private static void omen$explain(AbstractContainerMenu menu, ServerLevel level, Player player, CraftingContainer grid, ResultContainer result, @Nullable RecipeHolder<CraftingRecipe> last, CallbackInfo callback) {
		if (result.isEmpty() && player instanceof ServerPlayer crafter) {
			RecipeRules.explain(crafter, grid.asCraftInput(), level);
		}
	}
}
