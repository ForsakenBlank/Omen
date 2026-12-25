package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.setting.Choice;

/** If the commands of Minecraft that need an operator can be used. */
public enum Cheats implements Choice {
	NORMAL("normal", "Normal"),
	ON("on", "On"),
	OFF("off", "Off");

	private final String id;
	private final String label;

	Cheats(String id, String label) {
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
