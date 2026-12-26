package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.client.state.HudPart;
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
	private static final Identifier POSSESSED = Omen.id("possessed");

	private OmenHud() {
	}

	public static void register() {
		// Before chat, so that chat stays readable.
		add(WATCHED, (graphics, delta) -> WatchedHud.draw(graphics));
		add(POSSESSED, (graphics, delta) -> PossessHud.draw(graphics));
		add(STRIP, (graphics, delta) -> {
			HudParts.draw(graphics, HudPart.COOLDOWNS);
			HudParts.draw(graphics, HudPart.ACTIVE);
		});
		add(TRACKER, TrackerArrow::draw);
		add(CONSOLE, (graphics, delta) -> {
			// The debug screen of Minecraft uses the same places.
			if (!Minecraft.getInstance().getDebugOverlay().showDebugScreen()) {
				HudParts.draw(graphics, HudPart.DEBUG);
				HudParts.draw(graphics, HudPart.CONSOLE);
			}
		});
	}

	private static void add(Identifier id, HudElement element) {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id, whenVisible(element));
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
