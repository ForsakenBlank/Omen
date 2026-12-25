package com.forsakenblank.omen.features.spectate;

/** What someone does with Spectate. */
public sealed interface SpectateAction {
	/** @param name of a player, as the viewer knows them */
	record Watch(String name) implements SpectateAction {
	}

	/** @param step 1 for the next player and -1 for the one before */
	record Turn(int step) implements SpectateAction {
	}

	record ShowAll() implements SpectateAction {
	}

	record Stop() implements SpectateAction {
	}
}
