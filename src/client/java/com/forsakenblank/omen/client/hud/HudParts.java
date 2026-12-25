package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.state.HudPlace;
import com.forsakenblank.omen.client.ui.Area;

import net.minecraft.client.gui.GuiGraphics;

import org.jspecify.annotations.Nullable;

/** Draws the parts of the game screen that the player can move and scale. */
public final class HudParts {
	private HudParts() {
	}

	/** What a part shows now, or null when there is nothing to show. */
	private static @Nullable HudPanel now(HudPart part, int screenWidth) {
		HudPlace place = ClientData.hud(part);
		return switch (part) {
			case ACTIVE -> IconPanel.active(place, screenWidth);
			case COOLDOWNS -> IconPanel.cooldowns(place, screenWidth);
			case CONSOLE -> HudConsole.now(screenWidth);
			case DEBUG -> DebugPanel.now(screenWidth);
		};
	}

	/** Something to show while the player moves a part, also when it would be empty now. */
	private static HudPanel sample(HudPart part, int screenWidth) {
		HudPlace place = ClientData.hud(part);
		return switch (part) {
			case ACTIVE -> IconPanel.sample(true, place, screenWidth);
			case COOLDOWNS -> IconPanel.sample(false, place, screenWidth);
			case CONSOLE -> HudConsole.sample(screenWidth);
			case DEBUG -> DebugPanel.now(screenWidth);
		};
	}

	static void draw(GuiGraphics graphics, HudPart part) {
		HudPanel panel = ClientData.hud(part).shown ? now(part, graphics.guiWidth()) : null;

		if (panel != null) {
			draw(graphics, panel, areaOf(part, panel, graphics.guiWidth(), graphics.guiHeight()), ClientData.hud(part).factor());
		}
	}

	/** Where a part is while the player moves it. */
	public static Area sampleArea(HudPart part, int screenWidth, int screenHeight) {
		return areaOf(part, sample(part, screenWidth), screenWidth, screenHeight);
	}

	public static void drawSample(GuiGraphics graphics, HudPart part) {
		HudPanel panel = sample(part, graphics.guiWidth());
		draw(graphics, panel, areaOf(part, panel, graphics.guiWidth(), graphics.guiHeight()), ClientData.hud(part).factor());
	}

	private static Area areaOf(HudPart part, HudPanel panel, int screenWidth, int screenHeight) {
		return ClientData.hud(part).area(panel.width(), panel.height(), screenWidth, screenHeight);
	}

	private static void draw(GuiGraphics graphics, HudPanel panel, Area area, float factor) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(area.x(), area.y());
		graphics.pose().scale(factor);
		panel.draw(graphics);
		graphics.pose().popMatrix();
	}
}
