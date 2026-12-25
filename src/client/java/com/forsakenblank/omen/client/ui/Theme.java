package com.forsakenblank.omen.client.ui;

import com.forsakenblank.omen.client.state.ClientData;

import net.minecraft.util.ARGB;

/** Every colour of the interface. Nothing else in the UI has a colour of its own. The player picks the accent colour and how solid things are. */
public final class Theme {
	/** An accent colour darker than this cannot be read on a dark window. */
	private static final int LEAST_LIGHT = 90;
	private static final int WHITE = 255;

	private Theme() {
	}

	private static int solid(int colour) {
		return ARGB.opaque(colour);
	}

	/** Something that the player can make more or less see-through. */
	private static int glass(float alpha, int colour) {
		return ARGB.color(Math.min(1, alpha * ClientData.opacity / ClientData.DEFAULT_OPACITY), colour);
	}

	/** The colour that the player picked, lighter when it is too dark to read. */
	private static int readableAccent() {
		int colour = ClientData.accent;
		int light = (ARGB.red(colour) * 299 + ARGB.green(colour) * 587 + ARGB.blue(colour) * 114) / 1000;

		if (light >= LEAST_LIGHT) {
			return colour;
		}

		float part = (float) (LEAST_LIGHT - light) / (WHITE - light);
		return ARGB.color(lighter(ARGB.red(colour), part), lighter(ARGB.green(colour), part), lighter(ARGB.blue(colour), part));
	}

	private static int lighter(int value, float part) {
		return Math.round(value + (WHITE - value) * part);
	}

	public static int accent() {
		return solid(readableAccent());
	}

	/** Behind something that is selected or on. */
	public static int accentSoft() {
		return ARGB.color(0.28F, readableAccent());
	}

	/** Over the game, behind everything else. */
	public static int shade() {
		return 0x66000000;
	}

	public static int window() {
		return glass(ClientData.DEFAULT_OPACITY / 100F, 0x0D1014);
	}

	/** Popups and menus lie on top of other things, so they are never see-through. */
	public static int popup() {
		return solid(0x14181E);
	}

	public static int panel() {
		return glass(0.55F, 0x1C222A);
	}

	public static int bar() {
		return glass(0.7F, 0x171C23);
	}

	public static int line() {
		return solid(0x2E3742);
	}

	public static int button() {
		return solid(0x232B35);
	}

	public static int hover() {
		return solid(0x303B48);
	}

	/** Over something the mouse points at, when it has its own background. */
	public static int glow() {
		return 0x22FFFFFF;
	}

	public static int field() {
		return solid(0x0A0D10);
	}

	public static int text() {
		return solid(0xE8EDF2);
	}

	public static int textMuted() {
		return solid(0x9AA7B4);
	}

	public static int textDisabled() {
		return solid(0x5F6B77);
	}

	public static int good() {
		return solid(0x6FD08C);
	}

	public static int bad() {
		return solid(0xFF6B6B);
	}

	public static int danger() {
		return solid(0x5A2328);
	}

	public static int dangerHover() {
		return solid(0x7A2E35);
	}

	/** Over the icon of something that cannot be used now. */
	public static int unavailable() {
		return 0xA00D1014;
	}

	/** Behind things on the game screen. */
	public static int hud() {
		return glass(0.5F, 0x0D1014);
	}
}
