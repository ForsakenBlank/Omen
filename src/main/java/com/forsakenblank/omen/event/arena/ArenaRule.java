package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;

/** What an arena can allow or forbid. */
public enum ArenaRule implements Choice {
	BUILDING("Building", "Placing and breaking blocks, buckets, item frames and armour stands, and what explosions do to blocks. Doors, buttons and chests always work."),
	PVP("Fighting", "Players can hurt each other. Also counts when only one of them is inside."),
	ENTERING("Entering", "Walking or teleporting in. Someone who is moved in with /tp may always come in."),
	LEAVING("Leaving", "Walking or teleporting out. Someone who is moved out with /tp or who dies may always leave.");

	private final String label;
	private final String description;

	ArenaRule(String label, String description) {
		this.label = label;
		this.description = description;
	}

	@Override
	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String label() {
		return this.label;
	}

	public String about() {
		return this.description;
	}
}
