package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.RecipeRules;
import com.forsakenblank.omen.rules.tracking.ItemTracker;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
abstract class ResultSlotMixin {
	/** Without its recipe, Minecraft would give all ingredients back. */
	@WrapMethod(method = "getRemainingItems")
	private NonNullList<ItemStack> omen$keepRecipe(CraftingInput input, Level level, Operation<NonNullList<ItemStack>> original) {
		return RecipeRules.whileTaking(() -> original.call(input, level));
	}

	/** A new mace or super weapon counts before anyone else can craft one. */
	@Inject(method = "onTake", at = @At("TAIL"))
	private void omen$countNew(Player player, ItemStack result, CallbackInfo callback) {
		if (player instanceof ServerPlayer crafter) {
			ItemTracker.crafted(crafter, result);
		}
	}
}
