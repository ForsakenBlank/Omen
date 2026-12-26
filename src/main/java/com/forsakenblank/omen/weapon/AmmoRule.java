package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;

/** SWP-07: if a super weapon needs something for every shot. */
public enum AmmoRule implements Choice {
	SERVER("Like the server"),
	ALWAYS("Always"),
	NEVER("Never");

	private final String label;

	AmmoRule(String label) {
		this.label = label;
	}

	@Override
	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String label() {
		return this.label;
	}
}
