package com.forsakenblank.omen.features.inventoryview;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Another container without everything that happens when it is opened and closed. An Ender Chest that its owner has open at
 * the same time would otherwise think that the owner closed it.
 */
record OnlyItems(Container items) implements Container {
	@Override
	public int getContainerSize() {
		return this.items.getContainerSize();
	}

	@Override
	public boolean isEmpty() {
		return this.items.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.items.getItem(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return this.items.removeItem(slot, count);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return this.items.removeItemNoUpdate(slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.items.setItem(slot, stack);
	}

	@Override
	public int getMaxStackSize() {
		return this.items.getMaxStackSize();
	}

	@Override
	public void setChanged() {
		this.items.setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public void clearContent() {
		this.items.clearContent();
	}
}
