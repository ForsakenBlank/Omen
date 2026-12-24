package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The title of a part of a list, with a button for the whole part if it has one. */
public final class Heading extends Group implements Row {
	private final Component title;
	private final @Nullable UiButton button;

	public Heading(Component title) {
		this(title, null);
	}

	public Heading(Component title, @Nullable UiButton button) {
		this.title = title;
		this.button = button == null ? null : this.add(button);
	}

	@Override
	public int heightFor(int width) {
		return UiButton.HEIGHT + 2;
	}

	private int buttonWidth() {
		return this.button == null ? 0 : this.button.preferredWidth();
	}

	@Override
	protected void arrange() {
		if (this.button != null) {
			put(this.button, this.getRight() - this.buttonWidth(), this.getY(), this.buttonWidth(), UiButton.HEIGHT);
		}
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.text(graphics, this.title, this.getX() + 2, this.getY() + 5, this.getWidth() - this.buttonWidth() - 6, Theme.accent());
		graphics.fill(this.getX(), this.getBottom() - 1, this.getRight() - this.buttonWidth() - (this.button == null ? 0 : 3), this.getBottom(), Theme.line());
	}
}
