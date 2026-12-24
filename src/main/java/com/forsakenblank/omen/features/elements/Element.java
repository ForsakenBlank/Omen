package com.forsakenblank.omen.features.elements;

import com.forsakenblank.omen.setting.Choice;

public enum Element implements Choice {
	NONE("none", "None"),
	FIRE("fire", "Fire"),
	WATER("water", "Water"),
	EARTH("earth", "Earth");

	private final String id;
	private final String label;

	Element(String id, String label) {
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
