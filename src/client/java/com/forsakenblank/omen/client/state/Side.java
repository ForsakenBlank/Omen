package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Where the mini command line sticks to on Home. */
public enum Side {
	NONE("Not on Home"),
	TOP("Top"),
	BOTTOM("Bottom"),
	LEFT("Left"),
	RIGHT("Right"),
	TOP_LEFT("Top left"),
	TOP_RIGHT("Top right"),
	BOTTOM_LEFT("Bottom left"),
	BOTTOM_RIGHT("Bottom right");

	private final String label;

	Side(String label) {
		this.label = label;
	}

	public Component displayName() {
		return Text.tr("ui.side." + this.id(), this.label);
	}

	public boolean atTop() {
		return this == TOP || this == TOP_LEFT || this == TOP_RIGHT;
	}

	public boolean atRight() {
		return this == RIGHT || this == TOP_RIGHT || this == BOTTOM_RIGHT;
	}

	public boolean isCorner() {
		return this == TOP_LEFT || this == TOP_RIGHT || this == BOTTOM_LEFT || this == BOTTOM_RIGHT;
	}

	String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	static Side read(String id) {
		return valueOf(id.toUpperCase(Locale.ROOT));
	}
}
