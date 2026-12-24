package com.forsakenblank.omen.storage;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** A container screen with items that are not saved with the player who looks at it. See {@link StorageService}. */
public interface StorageMenu extends OmenMenu {
	/** What is shown. Two players who look at the same thing get the same object. */
	Object storage();

	/** The online player who carries what is shown, if there is one. */
	default @Nullable ServerPlayer carrier() {
		return null;
	}

	/** If items moved since the last save. */
	boolean isUnsaved();

	/** Saves what is shown. Things that are saved with a player only have to remember that it happened. */
	void saveContents();
}
