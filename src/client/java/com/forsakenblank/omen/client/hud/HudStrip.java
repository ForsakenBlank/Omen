package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.SpectateView;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;

import net.minecraft.client.gui.GuiGraphics;

/** Small icons in the bottom right corner for abilities that are on, on cooldown or out of charges. Those of the watched player, if there is one. */
final class HudStrip {
	private static final int SIZE = 20;
	private static final int STEP = 22;
	private static final int MARGIN = 2;
	/** The hotbar with an offhand slot next to it. */
	private static final int HOTBAR_HALF = 124;

	private HudStrip() {
	}

	static void draw(GuiGraphics graphics) {
		int perRow = Math.max(1, (graphics.guiWidth() / 2 - HOTBAR_HALF - MARGIN) / STEP);
		int index = 0;

		for (Feature feature : FeatureRegistry.all()) {
			ClientState.Status status = SpectateView.watched() == null ? ClientState.status(feature) : SpectateView.status(feature);

			if (isShown(feature, status)) {
				int x = graphics.guiWidth() - MARGIN - SIZE - index % perRow * STEP;
				int y = graphics.guiHeight() - MARGIN - SIZE - index / perRow * STEP;
				draw(graphics, feature, status, new Area(x, y, SIZE, SIZE));
				index++;
			}
		}
	}

	/** Traits are always on, so only their cooldown and charges are worth showing. */
	private static boolean isShown(Feature feature, ClientState.Status status) {
		return status.on() && !(feature instanceof Trait) || status.cooldownLeft() > 0 || status.chargesLeft() < status.maxCharges();
	}

	private static void draw(GuiGraphics graphics, Feature feature, ClientState.Status status, Area area) {
		boolean waiting = status.cooldownLeft() > 0 || status.maxCharges() > 0 && status.chargesLeft() == 0;
		Draw.box(graphics, area, Theme.hud(), status.on() ? Theme.accent() : Theme.line());
		Draw.icon(graphics, feature.icon(), area.x() + 2, area.y() + 2);

		if (waiting && !status.on()) {
			graphics.fill(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, Theme.unavailable());
		}

		if (status.on() && feature.levels() > 1) {
			graphics.drawString(Draw.font(), String.valueOf(status.level()), area.x() + 2, area.y() + 2, Theme.accent());
		}

		if (status.maxCharges() > 0) {
			Draw.rightText(graphics, Text.plain(String.valueOf(status.chargesLeft())), area.right() - 1, area.y() + 2, SIZE, Theme.textMuted());
		}

		long time = status.on() ? status.timeLeft() : status.cooldownLeft();

		if (time > 0) {
			Draw.rightText(graphics, Text.plain(Times.brief(time)), area.right() - 1, area.bottom() - Draw.TEXT_HEIGHT - 1, SIZE, Theme.text());
		}
	}
}
