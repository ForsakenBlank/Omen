package com.forsakenblank.omen.features.voidchest;

import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** What someone does with their Void chest. */
public sealed interface VoidAction {
	record Open(int page) implements VoidAction {
	}

	record ShowPages() implements VoidAction {
	}

	/** @param name empty for no name */
	record Rename(int page, String name) implements VoidAction {
	}

	/** @param icon null for the normal one */
	record SetIcon(int page, @Nullable Item icon) implements VoidAction {
	}

	record Search(String text) implements VoidAction {
	}

	record Deposit() implements VoidAction {
	}
}
