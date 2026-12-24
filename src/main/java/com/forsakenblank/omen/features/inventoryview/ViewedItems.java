package com.forsakenblank.omen.features.inventoryview;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.Container;

import org.jspecify.annotations.Nullable;

/** The items of a player that someone else looks at. The slots have the same numbers as in {@code Inventory}. */
interface ViewedItems {
	NameAndId owner();

	Container inventory();

	Container enderChest();

	/** Null when the owner is offline. */
	@Nullable ServerPlayer player();

	/** False when these are no longer the items of the player, for example because they joined, left or died. */
	boolean isCurrent();

	/** Saves them, unless that happens together with the player anyway. */
	void save();

	/** Somebody stopped looking at them. */
	void letGo();
}
