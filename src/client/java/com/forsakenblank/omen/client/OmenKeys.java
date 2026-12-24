package com.forsakenblank.omen.client;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.console.CommandLineScreen;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** The keys that can be changed in Minecraft's own controls. */
public final class OmenKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Omen.id("main"));
	private static final KeyMapping OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.omen.open", InputConstants.KEY_O, CATEGORY));
	private static final KeyMapping COMMAND_LINE = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.omen.command_line", InputConstants.KEY_I, CATEGORY));
	private static final KeyMapping DASH = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.omen.dash", InputConstants.KEY_R, CATEGORY));

	private OmenKeys() {
	}

	/** Registers the keys, by loading this class. */
	static void register() {
	}

	static void tick(Minecraft minecraft) {
		while (OPEN.consumeClick()) {
			if (minecraft.screen == null && minecraft.player != null) {
				minecraft.setScreen(new OmenScreen());
			}
		}

		while (COMMAND_LINE.consumeClick()) {
			if (minecraft.screen == null && minecraft.player != null) {
				minecraft.setScreen(new CommandLineScreen());
			}
		}
	}

	/** If the dash key was pressed since the last time this was asked. */
	public static boolean takeDash() {
		boolean pressed = false;

		while (DASH.consumeClick()) {
			pressed = true;
		}

		return pressed;
	}

	/** Opens and closes the Omen screen. */
	public static KeyMapping open() {
		return OPEN;
	}

	/** Types a command without opening the Omen screen. */
	public static KeyMapping commandLine() {
		return COMMAND_LINE;
	}
}
