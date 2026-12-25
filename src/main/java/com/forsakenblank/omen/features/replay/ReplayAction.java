package com.forsakenblank.omen.features.replay;

/** What someone does with death replays. */
public sealed interface ReplayAction {
	/** The last death of a player. */
	record Watch(String name) implements ReplayAction {
	}

	record ShowAll() implements ReplayAction {
	}

	record Stop() implements ReplayAction {
	}
}
