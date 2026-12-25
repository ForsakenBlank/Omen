package com.forsakenblank.omen.features.eavesdrop;

import com.forsakenblank.omen.setting.Choice;

/** What Eavesdrop has to do. */
enum ListenerAction implements Choice {
	PLACE("place", "Place a listener"),
	REMOVE("remove", "Remove this one"),
	CLEAR("clear", "Remove all");

	private final String id;
	private final String label;

	ListenerAction(String id, String label) {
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
