package com.forsakenblank.omen.client;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.KeyBind;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.PinTarget;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.Actions;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.home.AskScreen;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.UsePayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

/** The keys that the player gave to abilities, commands and macros. They work during the game, and not in a screen. */
public final class KeyBinds {
	/** The keys that are down now, and if they are kept from Minecraft. A key that is held counts once. */
	private static final Map<InputConstants.Key, Boolean> HELD = new HashMap<>();
	/** What was pressed since the last tick. A screen that opens later does not get the same key typed in it. */
	private static final List<PinTarget> PRESSED = new ArrayList<>();

	private KeyBinds() {
	}

	/**
	 * A key was pressed, or is still held. Gives true when Minecraft must not hear of it, which is only for keys that need
	 * Ctrl, Shift or Alt.
	 */
	public static boolean pressed(InputConstants.Key key) {
		Minecraft minecraft = Minecraft.getInstance();

		if (ClientData.KEYS.isEmpty() || minecraft.screen != null || minecraft.player == null) {
			return false;
		}

		Boolean kept = HELD.get(key);

		if (kept != null) {
			return kept;
		}

		// With G and Ctrl + G, only the second one counts while Ctrl is held.
		List<KeyBind> found = ClientData.KEYS.stream().filter(bind -> bind.keys.key().equals(key) && bind.keys.isHeldWith(minecraft)).toList();
		int most = found.stream().mapToInt(bind -> bind.keys.modifiers()).max().orElse(0);
		found.stream().filter(bind -> bind.keys.modifiers() == most).forEach(bind -> PRESSED.add(bind.target));
		boolean keep = most > 0;
		HELD.put(key, keep);
		return keep;
	}

	private static boolean isDown(Minecraft minecraft, InputConstants.Key key) {
		long window = minecraft.getWindow().handle();
		return switch (key.getType()) {
			case KEYSYM -> GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
			case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
			// Nobody can tell if these are down.
			case SCANCODE -> false;
		};
	}

	static void tick(Minecraft minecraft) {
		HELD.keySet().removeIf(key -> !isDown(minecraft, key));

		if (PRESSED.isEmpty()) {
			return;
		}

		List<PinTarget> targets = List.copyOf(PRESSED);
		PRESSED.clear();

		for (PinTarget target : targets) {
			if (minecraft.screen == null && minecraft.player != null) {
				run(minecraft, target);
			}
		}
	}

	private static void run(Minecraft minecraft, PinTarget target) {
		if (!target.available()) {
			minecraft.player.displayClientMessage(Text.bad(Text.tr("ui.keys.unavailable", "You cannot use %s here.", target.name())), true);
			return;
		}

		switch (target) {
			case PinTarget.OfFeature of -> {
				Feature feature = of.feature();

				if (feature != null && of.ask()) {
					minecraft.setScreen(new AskScreen(feature));
				} else if (feature != null && of.options().length() > UsePayload.MAX_OPTIONS_LENGTH) {
					Actions.use(feature, of.level(), of.options());
				} else if (feature != null && ClientState.connected()) {
					Quick.used(of);
					ClientPlayNetworking.send(new UsePayload(of.id(), of.level(), of.options()));
				}
			}
			case PinTarget.OfCommand of -> {
				Quick.used(of);
				Console.run(of.command());
			}
			case PinTarget.OfMacro of -> {
				Macro macro = of.macro();

				if (macro != null) {
					Quick.used(of);
					MacroRunner.toggle(macro);
				}
			}
			case PinTarget.OfPage of -> openScreen(minecraft, of);
			case PinTarget.OfTool of -> openScreen(minecraft, of);
			case PinTarget.OfFolder of -> openScreen(minecraft, of);
		}
	}

	/** For what only works in the Omen screen. */
	private static void openScreen(Minecraft minecraft, PinTarget target) {
		minecraft.setScreen(new OmenScreen());
		Actions.run(target);
	}
}
