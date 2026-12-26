package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.setting.Choice;

/** How the null members of a raid get there. */
public enum NullArrival implements Choice {
	SMOKE("smoke", "Out of smoke"),
	PEARLS("pearls", "With ender pearls from the sky");

	private final String id;
	private final String label;

	NullArrival(String id, String label) {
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
