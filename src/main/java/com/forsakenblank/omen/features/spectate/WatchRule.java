package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.setting.Choice;

/** Who someone without lives can watch. A new rule needs an entry here and a line in {@link DeadRules#allows}. */
public enum WatchRule implements Choice {
	ANYONE("anyone", "Anyone"),
	TEAM("team", "Teammates only"),
	ROLES("roles", "Players with chosen roles"),
	NOBODY("nobody", "Nobody");

	private final String id;
	private final String label;

	WatchRule(String id, String label) {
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
