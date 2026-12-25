package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.setting.Choice;

/** The weather that stays. */
public enum LockedWeather implements Choice {
	OFF("off", "Off"),
	CLEAR("clear", "Clear"),
	RAIN("rain", "Rain"),
	THUNDER("thunder", "Thunder");

	private final String id;
	private final String label;

	LockedWeather(String id, String label) {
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
