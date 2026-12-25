package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.ui.layer.UiScreen;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** What Omen draws over the game. */
public final class OmenHud {
	private static final Identifier STRIP = Omen.id("strip");
	private static final Identifier CONSOLE = Omen.id("console");
	private static final Identifier TRACKER = Omen.id("tracker");
	private static final Identifier WATCHED = Omen.id("watched");

	private OmenHud() {
	}

	public static void register() {
		// Before chat, so that chat stays readable.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, WATCHED, whenVisible((graphics, delta) -> WatchedHud.draw(graphics)));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, STRIP, whenVisible((graphics, delta) -> HudStrip.draw(graphics)));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, TRACKER, whenVisible(TrackerArrow::draw));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, CONSOLE, whenVisible((graphics, delta) -> {
			// The debug screen uses the same corner.
			if (ClientData.consoleOnHud && !Minecraft.getInstance().getDebugOverlay().showDebugScreen()) {
				HudConsole.draw(graphics);
			}
		}));
	}

	/** Hidden with F1, and behind the screens of Omen itself. */
	private static HudElement whenVisible(HudElement element) {
		return (graphics, delta) -> {
			if (!Minecraft.getInstance().options.hideGui && UiScreen.current() == null) {
				element.render(graphics, delta);
			}
		};
	}
}
