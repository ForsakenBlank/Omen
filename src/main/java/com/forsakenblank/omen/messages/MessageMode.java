package com.forsakenblank.omen.messages;

import com.forsakenblank.omen.setting.Choice;

/** What happens with death or join messages. */
public enum MessageMode implements Choice {
	SHOWN("shown", "Shown"),
	HIDDEN("hidden", "Hidden"),
	EDITED("edited", "Own text"),
	DISGUISED("disguised", "Disguised");

	private final String id;
	private final String label;

	MessageMode(String id, String label) {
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
