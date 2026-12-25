package com.forsakenblank.omen.lives;

import com.forsakenblank.omen.setting.Choice;

/** What happens to someone without lives. */
public enum OutRule implements Choice {
	SPECTATOR("spectator", "Spectator"),
	KICK("kick", "Kick"),
	BAN("ban", "Temporary ban"),
	GHOST("ghost", "Ghost");

	private final String id;
	private final String label;

	OutRule(String id, String label) {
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
