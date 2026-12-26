package com.forsakenblank.omen.features.traprune;

import com.forsakenblank.omen.setting.Choice;

/** Who sees a rune. */
public enum RuneSight implements Choice {
	OWNER("owner", "Only who placed it"),
	TEAM("team", "Their team too");

	private final String id;
	private final String label;

	RuneSight(String id, String label) {
		this.id = id;
		this.label = label;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}
}
