package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** A line of text to type in. */
public class TextField extends EditBox {
	private static final int PADDING = 4;

	private final List<Runnable> listeners = new ArrayList<>();
	private @Nullable Suggester suggester;
	private boolean drawing;

	public TextField(Component label, int maxLength) {
		super(Draw.font(), 0, UiButton.HEIGHT, label);
		this.setMaxLength(maxLength);
		this.setTextColor(Theme.text());
		this.setTextColorUneditable(Theme.textDisabled());
		this.setResponder(text -> List.copyOf(this.listeners).forEach(Runnable::run));
	}

	/** Runs when the text changes, and also when the cursor moves. */
	public final void onEdit(Runnable listener) {
		this.listeners.add(listener);
	}

	/** Shown while nothing is typed. */
	public TextField placeholder(Component text) {
		this.setHint(text.copy().withColor(Theme.textDisabled()));
		return this;
	}

	/** Shows what can be typed while typing. */
	public TextField suggest(Suggester.Source source, boolean whenEmpty) {
		this.suggester = new Suggester(this, source, whenEmpty);
		return this;
	}

	public final @Nullable Suggester suggester() {
		return this.suggester;
	}

	/** Changes the text without showing suggestions. */
	public final void setQuietly(String text) {
		this.setValue(text);

		if (this.suggester != null) {
			this.suggester.hide();
		}
	}

	/** Escape was pressed while typing here. Gives false when there is nothing to do here first. */
	public boolean escape() {
		return false;
	}

	/** If a click at this place leaves the keyboard here. Clicks on something that takes it itself always work. */
	public boolean staysAfterClick(double x, double y) {
		return true;
	}

	@Override
	public void setFocused(boolean focused) {
		boolean before = this.isFocused();
		super.setFocused(focused);

		if (this.suggester != null && before != focused) {
			this.suggester.focusChanged(focused);
		}
	}

	/** Text that was set before the field had its width is scrolled out of sight, so scroll again. */
	@Override
	public void setSize(int width, int height) {
		boolean resized = width != this.getWidth();
		super.setSize(width, height);

		if (resized) {
			int cursor = this.getCursorPosition();
			this.setCursorPosition(0);
			this.setCursorPosition(cursor);
		}
	}

	/** Minecraft draws its own border when there is one, but only a field with a border has room around the text. */
	@Override
	public boolean isBordered() {
		return !this.drawing && super.isBordered();
	}

	@Override
	public int getInnerWidth() {
		return this.getWidth() - 2 * PADDING;
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Draw.box(graphics, area, Theme.field(), this.isFocused() ? Theme.accent() : Theme.line());
		this.drawing = true;
		super.renderWidget(graphics, mouseX, mouseY, delta);
		this.drawing = false;
	}
}
