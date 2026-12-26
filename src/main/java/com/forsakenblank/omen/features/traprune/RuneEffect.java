package com.forsakenblank.omen.features.traprune;

import com.forsakenblank.omen.setting.Choice;

/** What a rune does to whoever steps on it. */
public enum RuneEffect implements Choice {
	SLOW("slow", "Slow", 1, 0x8BAFE0),
	GLOW("glow", "Glow", 1, 0xF5F0A0),
	ALARM("alarm", "Alarm", 1, 0xF2B63C),
	POISON("poison", "Poison", 2, 0x87A363),
	LAUNCH("launch", "Launch", 2, 0xBDF2FF),
	EXPLOSION("explosion", "Explosion", 3, 0xFF5A36);

	private final String id;
	private final String label;
	private final int level;
	private final int colour;

	/** @param level the lowest level of the ability that has it */
	RuneEffect(String id, String label, int level, int colour) {
		this.id = id;
		this.label = label;
		this.level = level;
		this.colour = colour;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	int level() {
		return this.level;
	}

	int colour() {
		return this.colour;
	}
}
