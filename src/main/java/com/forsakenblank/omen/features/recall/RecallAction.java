package com.forsakenblank.omen.features.recall;

/** What is typed after the level. Nothing means going back to the mark. */
public sealed interface RecallAction {
	record Set() implements RecallAction {
	}

	record With(String name) implements RecallAction {
	}
}
