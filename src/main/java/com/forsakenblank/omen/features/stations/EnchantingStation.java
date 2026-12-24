package com.forsakenblank.omen.features.stations;

import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Items;

/** The enchanting table, which also has a number of bookshelves. */
public final class EnchantingStation extends Station {
	/** More than this makes no difference in Minecraft. */
	private static final int MOST_SHELVES = 15;

	private final Setting<Integer> shelves = this.setting(Setting.of("bookshelves", new WholeType(0, MOST_SHELVES), MOST_SHELVES)
		.name("Bookshelves")
		.describe("How many bookshelves the table counts, wherever it is opened. 15 is enough for the best enchantments."));

	public EnchantingStation() {
		super(info("enchanting_table", "Portable enchanting table", Items.ENCHANTING_TABLE, "enchanting", "Open an enchanting table anywhere."),
			List.of(Items.ENCHANTING_TABLE), "container.enchant", EnchantingStation::open);
	}

	private static PortableEnchanting open(int id, Inventory inventory, ContainerLevelAccess access, Visit visit) {
		return new PortableEnchanting(id, inventory, access, visit, visit.activation().setting(((EnchantingStation) visit.station()).shelves));
	}
}
