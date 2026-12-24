package com.forsakenblank.omen.core;

import com.forsakenblank.omen.setting.Choice;

/** Whether players need Omen on their own game to join. */
public enum ClientMode implements Choice {
	EVERYONE("everyone", "Everyone needs Omen"),
	OPTIONAL("optional", "Optional");

	private final String id;
	private final String label;

	ClientMode(String id, String label) {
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
