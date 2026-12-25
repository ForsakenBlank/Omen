package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.setting.Choice;

/** What happens to enchantments that are above the cap already. */
public enum ExistingItems implements Choice {
	KEPT("kept", "Keep"),
	LOWERED("lowered", "Lower");

	private final String id;
	private final String label;

	ExistingItems(String id, String label) {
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
