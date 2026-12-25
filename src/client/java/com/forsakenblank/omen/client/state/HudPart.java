package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** What Omen shows on the game screen and the player can move. The places are the ones it starts with. */
public enum HudPart {
	ACTIVE("Active abilities", 1, 1, true),
	COOLDOWNS("Cooldowns", 0, 1, true),
	CONSOLE("Mini command line", 0, 0, false),
	DEBUG("Debug overlay", 0, 0.35, false);

	private final String label;
	final double x;
	final double y;
	final boolean shown;

	HudPart(String label, double x, double y, boolean shown) {
		this.label = label;
		this.x = x;
		this.y = y;
		this.shown = shown;
	}

	public Component displayName() {
		return Text.tr("ui.hud.part." + this.id(), this.label);
	}

	String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
