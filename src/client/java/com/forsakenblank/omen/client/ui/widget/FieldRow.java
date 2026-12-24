package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** A name on the left, and something to fill in on the right. */
public final class FieldRow extends Group implements Row {
	private static final int PADDING = 5;
	private static final int HEIGHT = UiButton.HEIGHT + 2 * PADDING;
	private static final int MAX_WIDTH = 170;

	private final Component name;
	private final AbstractWidget widget;

	public FieldRow(Component name, AbstractWidget widget) {
		this.name = name;
		this.widget = this.add(widget);
	}

	@Override
	public int heightFor(int width) {
		return HEIGHT;
	}

	@Override
	protected void arrange() {
		int width = this.widget instanceof Toggle ? Toggle.WIDTH : Math.min(MAX_WIDTH, this.getWidth() * 3 / 5);
		put(this.widget, this.getRight() - PADDING - width, this.getY() + PADDING, width, UiButton.HEIGHT);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.box(graphics, this.area(), Theme.panel(), Theme.line());
		Draw.text(graphics, this.name, this.getX() + PADDING, this.getY() + (HEIGHT - Draw.TEXT_HEIGHT) / 2, this.widget.getX() - this.getX() - 2 * PADDING, Theme.text());
	}
}
