package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Text that uses as many lines as it needs. */
public class Label extends AbstractWidget implements Row {
	private int colour = Theme.text();

	public Label(Component text) {
		super(0, 0, 0, 0, text);
		// Nothing to click, so the keyboard skips it.
		this.active = false;
	}

	public Label colour(int colour) {
		this.colour = colour;
		return this;
	}

	@Override
	public int heightFor(int width) {
		return Draw.font().split(this.getMessage(), Math.max(1, width)).size() * Draw.LINE_HEIGHT;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int y = this.getY() + 1;

		for (FormattedCharSequence line : Draw.font().split(this.getMessage(), Math.max(1, this.getWidth()))) {
			graphics.drawString(Draw.font(), line, this.getX(), y, this.colour);
			y += Draw.LINE_HEIGHT;
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
