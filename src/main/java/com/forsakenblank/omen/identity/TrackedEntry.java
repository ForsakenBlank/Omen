package com.forsakenblank.omen.identity;

import net.minecraft.server.level.ServerPlayer;

/** Minecraft's list of the games that show one entity. */
public interface TrackedEntry {
	/** Takes the entity out of a game. */
	void omen$remove(ServerPlayer viewer);

	/** Shows the entity in a game when it should be there, and takes it out when not. */
	void omen$update(ServerPlayer viewer);

	/** If this game has the entity right now. */
	boolean omen$isShownTo(ServerPlayer viewer);
}
