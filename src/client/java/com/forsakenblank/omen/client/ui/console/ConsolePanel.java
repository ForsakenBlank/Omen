package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import com.mojang.blaze3d.platform.InputConstants;

/** Console output with a line to type in under it. The Console tab and the mini command line are both this. */
public class ConsolePanel extends Group {
	private static final int GAP = 3;
	/** What is needed besides the lines of output. */
	private static final int AROUND = UiButton.HEIGHT + Draw.LINE_HEIGHT + GAP;

	private final ConsoleView view = this.add(new ConsoleView());
	private final ConsoleInput input;

	/** @param afterRun what else happens when a command was typed */
	public ConsolePanel(Runnable afterRun) {
		this.input = this.add(new ConsoleInput(() -> {
			this.view.toEnd();
			afterRun.run();
		}));
	}

	public final ConsoleInput input() {
		return this.input;
	}

	public static int heightFor(int lines) {
		return AROUND + lines * Draw.LINE_HEIGHT;
	}

	/** The part that is not a border. */
	protected Area content() {
		return this.area();
	}

	@Override
	protected void arrange() {
		Area area = this.content();
		put(this.view, area.x() + 2, area.y(), area.width() - 2, Math.max(0, area.height() - AROUND));
		put(this.input, area.x(), area.bottom() - UiButton.HEIGHT, area.width(), UiButton.HEIGHT);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Component help = this.input.help();

		if (help != null) {
			Draw.text(graphics, help, this.input.getX() + 4, this.input.getY() - Draw.LINE_HEIGHT, this.input.getWidth() - 8, Theme.textMuted());
		}
	}

	/** After clicking on the output, typing goes to the input again. */
	private void backToInput() {
		if (this.getFocused() == this.view) {
			this.setFocused(this.input);
		}
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		this.backToInput();
		return super.charTyped(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		this.backToInput();

		if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
			this.view.page(event.key() == InputConstants.KEY_PAGEUP ? -1 : 1);
			return true;
		}

		return super.keyPressed(event);
	}
}
