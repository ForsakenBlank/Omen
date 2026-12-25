package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;

/** How the TNT of an orbital strike cannon comes down. */
public enum StrikeShape implements Choice {
	/** Rings that open up while they fall, and go off from the middle outwards. */
	NUKE("Nuke"),
	/** A narrow column that digs down to bedrock. */
	STAB("Stab"),
	/** A row that goes off away from the shooter. */
	LINE("Line"),
	/** Anywhere in a circle. */
	SCATTER("Scatter");

	private final String label;

	StrikeShape(String label) {
		this.label = label;
	}

	@Override
	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String label() {
		return this.label;
	}
}
