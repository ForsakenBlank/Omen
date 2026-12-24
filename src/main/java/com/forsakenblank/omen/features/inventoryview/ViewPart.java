package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.setting.Choice;

/** What someone looks at. */
public enum ViewPart implements Choice {
	/** With armour and offhand. */
	INVENTORY("inventory", "Inventory"),
	ENDER_CHEST("ender", "Ender Chest");

	private final String id;
	private final String label;

	ViewPart(String id, String label) {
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
