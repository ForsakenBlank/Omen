package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.items.recipe.OmenRecipe;
import com.forsakenblank.omen.items.recipe.OwnRecipes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Furnaces, blast furnaces and smokers. */
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class AbstractFurnaceBlockEntityMixin {
	@Unique
	private static final int OMEN_FUEL = 1;
	@Unique
	private static final int OMEN_RESULT = 2;

	/** Hoppers. An Omen item is never fuel, whatever it is made of. */
	@ModifyReturnValue(method = "canPlaceItem", at = @At("RETURN"))
	private boolean omen$refuseFuel(boolean fits, @Local(argsOnly = true) int slot, @Local(argsOnly = true) ItemStack stack) {
		return fits && !(slot == OMEN_FUEL && ItemRules.isOmenItem(stack));
	}

	/** Minecraft thinks that cooking always makes one item, so it only looks for room for one. */
	@ModifyReturnValue(method = "canBurn", at = @At("RETURN"))
	private static boolean omen$needRoom(boolean fits, RegistryAccess registries, @Nullable RecipeHolder<? extends AbstractCookingRecipe> recipe, SingleRecipeInput input, NonNullList<ItemStack> items, int most) {
		ItemStack made = items.get(OMEN_RESULT);
		return fits && (made.isEmpty() || recipe == null || !(recipe.value() instanceof OmenRecipe own)
			|| made.getCount() + own.make().getCount() <= Math.min(most, made.getMaxStackSize()));
	}

	@ModifyArg(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;grow(I)V"))
	private static int omen$growByAll(int one, @Local(ordinal = 1) ItemStack made) {
		return made.getCount();
	}

	/** Comes every time that something is done. */
	@Inject(method = "setRecipeUsed", at = @At("HEAD"))
	private void omen$countRecipe(@Nullable RecipeHolder<?> recipe, CallbackInfo callback) {
		if (recipe != null) {
			OwnRecipes.made(recipe);
		}
	}
}
