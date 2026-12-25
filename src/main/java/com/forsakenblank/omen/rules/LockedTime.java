package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.setting.Choice;

/** Where the sun stays. */
public enum LockedTime implements Choice {
	OFF("off", "Off", -1),
	NOW("now", "As it is now", -1),
	SUNRISE("sunrise", "Sunrise", 0),
	DAY("day", "Day", 1000),
	NOON("noon", "Noon", 6000),
	SUNSET("sunset", "Sunset", 12000),
	NIGHT("night", "Night", 13000),
	MIDNIGHT("midnight", "Midnight", 18000),
	CUSTOM("custom", "Own time", -1);

	private final String id;
	private final String label;
	/** The time of day in ticks, or -1 when it is not always the same. */
	final int ticks;

	LockedTime(String id, String label, int ticks) {
		this.id = id;
		this.label = label;
		this.ticks = ticks;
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
