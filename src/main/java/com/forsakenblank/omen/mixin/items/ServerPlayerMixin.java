package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.recipe.OwnRecipes;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** Comes once for everything that is taken out of a crafting table or stonecutter, also with a shift click. */
	@Inject(method = "triggerRecipeCrafted", at = @At("HEAD"))
	private void omen$countRecipe(RecipeHolder<?> recipe, List<ItemStack> items, CallbackInfo callback) {
		OwnRecipes.taken((ServerPlayer) (Object) this, recipe);
	}
}
