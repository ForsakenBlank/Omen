package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;

/** A press of a mouse button with an Omen item in the hand. Holding it down is one press. */
public enum ItemClick {
	RIGHT("right", "Right click"),
	LEFT("left", "Left click");

	private final String id;
	private final String label;

	ItemClick(String id, String label) {
		this.id = id;
		this.label = label;
	}

	public Component displayName() {
		return Text.tr("items.click." + this.id, this.label);
	}
}
