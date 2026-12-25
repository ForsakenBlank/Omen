package com.forsakenblank.omen.event;

import com.forsakenblank.omen.setting.Choice;

/** What the sidebar has a line for. */
public enum BoardList implements Choice {
	PLAYERS("players", "Players"),
	TEAMS("teams", "Teams");

	private final String id;
	private final String label;

	BoardList(String id, String label) {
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
