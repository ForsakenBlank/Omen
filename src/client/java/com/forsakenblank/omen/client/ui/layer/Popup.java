package com.forsakenblank.omen.client.ui.layer;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.UiButton;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** A small window in the middle with a title, something in it, and buttons at the bottom. */
public abstract class Popup extends Layer {
	private static final int MARGIN = 6;
	private static final int PADDING = 7;
	private static final int TITLE_HEIGHT = 18;
	private static final int BUTTON_GAP = 4;
	private static final int PROBLEM_HEIGHT = 12;

	private final Component title;
	private final int width;
	private final List<UiButton> buttons = new ArrayList<>();
	private @Nullable Component problem;
	private Area window = Area.NOTHING;

	protected Popup(Component title, int width) {
		this.title = title;
		this.width = width;
	}

	/** Adds a button at the bottom, from left to right. */
	protected final UiButton button(UiButton button) {
		this.buttons.add(button);
		return this.add(button);
	}

	/** The height that shows everything. It gets less when the screen is too small. */
	protected abstract int contentHeight(int width);

	protected abstract void arrangeContent(Area area);

	/** Shows what is wrong with what was filled in. */
	protected final void problem(@Nullable Component problem) {
		this.problem = problem;
		this.rearrange();
	}

	protected final void close() {
		UiScreen.close(this);
	}

	/** Enter was pressed in a text field. */
	protected void confirm() {
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (super.keyPressed(event)) {
			return true;
		}

		if (event.isConfirmation() && this.typingIn() != null) {
			this.confirm();
			return true;
		}

		return false;
	}

	private int bottomHeight() {
		return (this.buttons.isEmpty() ? 0 : UiButton.HEIGHT + PADDING) + (this.problem == null ? 0 : PROBLEM_HEIGHT);
	}

	@Override
	protected final void arrange(int screenWidth, int screenHeight) {
		int innerWidth = Math.min(this.width, screenWidth - 2 * MARGIN) - 2 * PADDING;
		int around = TITLE_HEIGHT + 2 * PADDING + this.bottomHeight();
		this.window = Area.centred(screenWidth, screenHeight, this.width, this.contentHeight(innerWidth) + around, MARGIN);
		this.arrangeContent(this.window.cutTop(TITLE_HEIGHT).inset(PADDING).cutBottom(this.bottomHeight()));

		int buttonWidth = this.buttons.isEmpty() ? 0 : (innerWidth + BUTTON_GAP) / this.buttons.size() - BUTTON_GAP;
		int x = this.window.x() + PADDING;

		for (UiButton button : this.buttons) {
			button.setRectangle(buttonWidth, UiButton.HEIGHT, x, this.window.bottom() - PADDING - UiButton.HEIGHT);
			x += buttonWidth + BUTTON_GAP;
		}
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Theme.shade());
		Draw.box(graphics, this.window, Theme.popup(), Theme.line());
		graphics.fill(this.window.x(), this.window.y(), this.window.right(), this.window.y() + 1, Theme.accent());
		Draw.text(graphics, this.title, this.window.x() + PADDING, this.window.y() + PADDING, this.window.width() - 2 * PADDING, Theme.accent());

		if (this.problem != null) {
			int y = this.window.bottom() - PADDING - this.bottomHeight() + 2;
			Draw.text(graphics, this.problem, this.window.x() + PADDING, y, this.window.width() - 2 * PADDING, Theme.bad());
		}
	}
}
