package com.forsakenblank.omen.features.homes;

/** What someone does with their homes. */
public sealed interface HomeAction {
	record Go(String name) implements HomeAction {
	}

	record Save(String name) implements HomeAction {
	}

	record Delete(String name) implements HomeAction {
	}

	record ShowAll() implements HomeAction {
	}
}
