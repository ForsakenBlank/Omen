package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.setting.Choice;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Where an own recipe is made. */
public enum RecipeKind implements Choice {
	SHAPED("shaped", "Crafting, shaped", Items.CRAFTING_TABLE, 0),
	SHAPELESS("shapeless", "Crafting, shapeless", Items.CRAFTING_TABLE, 0),
	FURNACE("furnace", "Furnace", Items.FURNACE, 200),
	BLAST_FURNACE("blast_furnace", "Blast furnace", Items.BLAST_FURNACE, 100),
	SMOKER("smoker", "Smoker", Items.SMOKER, 100),
	CAMPFIRE("campfire", "Campfire", Items.CAMPFIRE, 600),
	STONECUTTER("stonecutter", "Stonecutter", Items.STONECUTTER, 0);

	/** The places of a crafting grid. */
	public static final int GRID = 9;
	public static final int GRID_WIDTH = 3;

	private final String id;
	private final String label;
	private final Item station;
	private final int time;

	RecipeKind(String id, String label, Item station, int time) {
		this.id = id;
		this.label = label;
		this.station = station;
		this.time = time;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	public Item station() {
		return this.station;
	}

	public boolean isCrafting() {
		return this == SHAPED || this == SHAPELESS;
	}

	public boolean isCooking() {
		return this.time > 0;
	}

	/** How long Minecraft's own recipes take, in ticks. 0 when it happens at once. */
	public int normalTime() {
		return this.time;
	}

	/** How many places there are for ingredients. */
	public int places() {
		return this.isCrafting() ? GRID : 1;
	}
}
