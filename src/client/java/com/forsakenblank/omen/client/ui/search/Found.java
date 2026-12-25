package com.forsakenblank.omen.client.ui.search;

import com.forsakenblank.omen.client.ui.Picture;

import java.util.List;
import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * Something that can be found with the search bar.
 *
 * @param kind  what it is, or where it is
 * @param text  everything it can be found by, in lower case, starting with the name
 * @param open  what happens when it is picked
 */
record Found(Picture picture, Component name, Component kind, String text, Runnable open) {
	private static final int NAME_STARTS = 0;
	private static final int WORD_STARTS = 1;
	private static final int IN_NAME = 2;
	private static final int ELSEWHERE = 3;
	/** It does not fit. */
	static final int NOT = -1;

	/** @param more what it can also be found by, such as its description */
	static Found of(Picture picture, Component name, Component kind, String more, Runnable open) {
		return new Found(picture, name, kind, (name.getString() + "\n" + kind.getString() + "\n" + more).toLowerCase(Locale.ROOT), open);
	}

	/** How well this fits, where lower is better, or {@link #NOT}. */
	int fit(String typed, List<String> words) {
		if (!words.stream().allMatch(this.text::contains)) {
			return NOT;
		}

		String ownName = this.text.substring(0, this.text.indexOf('\n'));

		if (ownName.startsWith(typed)) {
			return NAME_STARTS;
		}

		return ownName.contains(" " + typed) ? WORD_STARTS : words.stream().allMatch(ownName::contains) ? IN_NAME : ELSEWHERE;
	}
}
