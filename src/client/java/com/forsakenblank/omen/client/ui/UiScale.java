package com.forsakenblank.omen.client.ui;

import com.forsakenblank.omen.client.state.ClientData;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Gives the Omen screen a GUI scale of its own while it is open. Minecraft lowers a scale that does not fit in the window,
 * so the screen always has the room that it needs.
 */
public final class UiScale {
	private UiScale() {
	}

	/** The scale to use now, when Minecraft wants this one. */
	public static int scale(int wanted) {
		return Minecraft.getInstance().screen instanceof OmenScreen && ClientData.uiScale != ClientData.SAME_SCALE ? limited(ClientData.uiScale) : wanted;
	}

	/** The largest scale that fits in the window. */
	public static int largest() {
		return Math.min(ClientData.MAX_SCALE, limited(ClientData.MAX_SCALE));
	}

	private static int limited(int scale) {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.getWindow().calculateScale(scale, minecraft.isEnforceUnicode());
	}

	/** The Omen screen opens. Comes before it is told how large it is. */
	static void enter() {
		if (ClientData.uiScale != ClientData.SAME_SCALE) {
			Minecraft.getInstance().getWindow().setGuiScale(limited(ClientData.uiScale));
		}
	}

	/** The Omen screen closes. The next screen gets the normal scale. */
	static void leave() {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.getWindow().setGuiScale(limited(minecraft.options.guiScale().get()));
	}

	/** The player picked another scale. */
	public static void changed() {
		Minecraft minecraft = Minecraft.getInstance();
		Window window = minecraft.getWindow();
		Screen screen = minecraft.screen;
		window.setGuiScale(scale(limited(minecraft.options.guiScale().get())));

		if (screen != null) {
			screen.resize(window.getGuiScaledWidth(), window.getGuiScaledHeight());
		}
	}
}
