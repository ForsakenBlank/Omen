package com.forsakenblank.omen.items;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * What an Omen item must not be used for. It only looks like the item it is made of, so nothing in Minecraft may change it, use
 * it up or put it in the world. Also see the mixins. Recipes are the one exception: an own recipe can ask for a certain Omen item.
 */
public final class ItemRules {
	private static final int FUEL_SLOT = 1;

	private ItemRules() {
	}

	public static boolean isOmenItem(ItemStack stack) {
		return ItemTag.isOn(stack);
	}

	/** If there is an Omen item in what goes into a recipe. */
	public static boolean hasOmenItem(RecipeInput input) {
		for (int slot = 0; slot < input.size(); slot++) {
			if (isOmenItem(input.getItem(slot))) {
				return true;
			}
		}

		return false;
	}

	/**
	 * If a screen has to refuse putting this in a slot. Crafting tables, crafters, stonecutters and the top of a furnace take
	 * everything, because recipes are asked there.
	 */
	public static boolean refusesSlot(AbstractContainerMenu menu, Slot slot, ItemStack stack) {
		if (slot.container instanceof Inventory || !isOmenItem(stack)) {
			return false;
		}

		return menu instanceof AnvilMenu
			|| menu instanceof GrindstoneMenu
			|| menu instanceof SmithingMenu
			|| menu instanceof EnchantmentMenu
			|| menu instanceof BrewingStandMenu
			|| menu instanceof MerchantMenu
			|| menu instanceof BeaconMenu
			|| menu instanceof LoomMenu
			|| menu instanceof CartographyTableMenu
			|| menu instanceof AbstractFurnaceMenu && slot.getContainerSlot() == FUEL_SLOT;
	}
}
