package com.forsakenblank.omen.lives;

import com.forsakenblank.omen.setting.Choice;

import java.util.Locale;

import net.minecraft.ChatFormatting;

/** The colours a name can have. Name tags are coloured with teams, and those only have the colours of Minecraft. */
public enum LifeColour implements Choice {
	GREEN(ChatFormatting.GREEN, "Green"),
	DARK_GREEN(ChatFormatting.DARK_GREEN, "Dark green"),
	YELLOW(ChatFormatting.YELLOW, "Yellow"),
	GOLD(ChatFormatting.GOLD, "Gold"),
	RED(ChatFormatting.RED, "Red"),
	DARK_RED(ChatFormatting.DARK_RED, "Dark red"),
	LIGHT_PURPLE(ChatFormatting.LIGHT_PURPLE, "Pink"),
	DARK_PURPLE(ChatFormatting.DARK_PURPLE, "Purple"),
	AQUA(ChatFormatting.AQUA, "Aqua"),
	DARK_AQUA(ChatFormatting.DARK_AQUA, "Dark aqua"),
	BLUE(ChatFormatting.BLUE, "Blue"),
	DARK_BLUE(ChatFormatting.DARK_BLUE, "Dark blue"),
	WHITE(ChatFormatting.WHITE, "White"),
	GRAY(ChatFormatting.GRAY, "Grey"),
	DARK_GRAY(ChatFormatting.DARK_GRAY, "Dark grey"),
	BLACK(ChatFormatting.BLACK, "Black");

	private final ChatFormatting formatting;
	private final String label;

	LifeColour(ChatFormatting formatting, String label) {
		this.formatting = formatting;
		this.label = label;
	}

	public ChatFormatting formatting() {
		return this.formatting;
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
