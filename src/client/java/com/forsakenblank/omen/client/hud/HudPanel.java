package com.forsakenblank.omen.client.hud;

import net.minecraft.client.gui.GuiGraphics;

/** What a part of the game screen shows right now. It draws from 0, 0 in its normal size, and {@link HudParts} puts it in its place. */
interface HudPanel {
	int width();

	int height();

	void draw(GuiGraphics graphics);
}
