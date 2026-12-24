package com.forsakenblank.omen.features.stations;

import com.forsakenblank.omen.storage.OmenMenu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;

/** An enchanting table that counts as many bookshelves as its setting says. */
public final class PortableEnchanting extends EnchantmentMenu implements OmenMenu {
	private final Station.Visit visit;
	private final int shelves;

	PortableEnchanting(int id, Inventory inventory, ContainerLevelAccess access, Station.Visit visit, int shelves) {
		super(id, inventory, access);
		this.visit = visit;
		this.shelves = shelves;
	}

	public int shelves() {
		return this.shelves;
	}

	@Override
	public boolean stillValid(Player player) {
		return this.visit.goesOn();
	}
}
