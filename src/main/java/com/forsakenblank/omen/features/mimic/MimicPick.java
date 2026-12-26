package com.forsakenblank.omen.features.mimic;

import com.forsakenblank.omen.setting.Choice;

public enum MimicPick implements Choice {
	RANDOM("random", "Random"),
	LIST("list", "Picks from a list");

	private final String id;
	private final String label;

	MimicPick(String id, String label) {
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
