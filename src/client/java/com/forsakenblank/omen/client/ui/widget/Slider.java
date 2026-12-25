package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.core.Text;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/** Picks a whole number by dragging. The arrow keys work too. */
public class Slider extends AbstractWidget {
	private static final int KNOB_WIDTH = 5;
	private static final int VALUE_WIDTH = 24;

	private final int min;
	private final int max;
	private final IntConsumer onChange;
	private @Nullable IntSupplier source;
	private int value;

	public Slider(Component label, int min, int max, int value, IntConsumer onChange) {
		super(0, 0, 0, UiButton.HEIGHT, label);
		this.min = min;
		this.max = max;
		this.value = Mth.clamp(value, min, max);
		this.onChange = onChange;
	}

	/** Always shows this value, instead of what was picked last. */
	public Slider follow(IntSupplier source) {
		this.source = source;
		return this;
	}

	private int value() {
		return this.source == null ? this.value : Mth.clamp(this.source.getAsInt(), this.min, this.max);
	}

	private void set(int value) {
		int allowed = Mth.clamp(value, this.min, this.max);

		if (allowed != this.value()) {
			this.value = allowed;
			this.onChange.accept(allowed);
		}
	}

	private int trackWidth() {
		return this.getWidth() - VALUE_WIDTH - KNOB_WIDTH;
	}

	private void setFromMouse(double mouseX) {
		double part = (mouseX - this.getX() - KNOB_WIDTH / 2.0) / Math.max(1, this.trackWidth());
		this.set(this.min + (int) Math.round(part * (this.max - this.min)));
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		this.setFromMouse(event.x());
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double byX, double byY) {
		this.setFromMouse(event.x());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isLeft() || event.isRight()) {
			this.set(this.value() + (event.isRight() ? 1 : -1));
			return true;
		}

		return false;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int middle = this.getY() + this.getHeight() / 2;
		int knobX = this.getX() + this.trackWidth() * (this.value() - this.min) / Math.max(1, this.max - this.min);
		graphics.fill(this.getX(), middle - 1, this.getX() + this.trackWidth() + KNOB_WIDTH, middle + 1, Theme.line());
		graphics.fill(this.getX(), middle - 1, knobX, middle + 1, Theme.accent());
		Area knob = new Area(knobX, middle - 5, KNOB_WIDTH, 10);
		Draw.box(graphics, knob, Theme.accent(), this.isHoveredOrFocused() ? Theme.text() : Theme.accent());
		Draw.rightText(graphics, Text.plain(String.valueOf(this.value())), this.getRight(), middle - Draw.TEXT_HEIGHT / 2, VALUE_WIDTH, Theme.text());
		this.handleCursor(graphics);
	}

	@Override
	protected MutableComponent createNarrationMessage() {
		return Component.empty().append(this.getMessage()).append(": " + this.value());
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.createNarrationMessage());
	}
}
