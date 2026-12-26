package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;

/** The sounds of goat horns, in the order of Minecraft. */
public enum HornSound implements Choice {
	PONDER("Ponder"),
	SING("Sing"),
	SEEK("Seek"),
	FEEL("Feel"),
	ADMIRE("Admire"),
	CALL("Call"),
	YEARN("Yearn"),
	DREAM("Dream");

	private final String label;

	HornSound(String label) {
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
