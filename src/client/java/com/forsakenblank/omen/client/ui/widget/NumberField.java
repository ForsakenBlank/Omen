package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.WholeType;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** A whole number that is kept on the server, with buttons to make it one lower or higher. Ten with Shift. */
public final class NumberField extends Group {
	private static final int BUTTON_WIDTH = 16;
	private static final int GAP = 2;
	private static final int MAX_DIGITS = 11;
	/** Ticks without another press before the number is sent, so that several presses are one change. */
	private static final int SEND_AFTER = 8;

	private final WholeType type;
	private final ValueField field;
	private final UiButton less = this.add(new UiButton(Text.plain("-"), () -> this.step(-1)));
	private final UiButton more;
	private int sendIn;

	public NumberField(Component label, WholeType type, Supplier<Integer> value, Consumer<Integer> onChange) {
		this.type = type;
		this.field = this.add(new ValueField(label, MAX_DIGITS, () -> type.format(value.get()), typed -> onChange.accept(type.parse(typed))).within(this));
		this.more = this.add(new UiButton(Text.plain("+"), () -> this.step(1)));
		this.setHeight(UiButton.HEIGHT);
	}

	private void step(int direction) {
		int now;

		try {
			now = this.type.parse(this.field.getValue());
		} catch (RefusedException e) {
			now = this.type.min;
		}

		int step = Minecraft.getInstance().hasShiftDown() ? 10 : 1;
		// First, because the field remembers what was in it when it gets the keyboard.
		this.setFocused(this.field);
		this.field.setQuietly(this.type.format(Math.clamp((long) now + direction * step, this.type.min, this.type.max)));
		this.sendIn = SEND_AFTER;
	}

	@Override
	public void tick() {
		super.tick();

		if (this.sendIn > 0 && --this.sendIn == 0) {
			this.field.send();
		}
	}

	@Override
	protected void arrange() {
		put(this.less, this.getX(), this.getY(), BUTTON_WIDTH, this.getHeight());
		put(this.field, this.getX() + BUTTON_WIDTH + GAP, this.getY(), this.getWidth() - 2 * (BUTTON_WIDTH + GAP), this.getHeight());
		put(this.more, this.getRight() - BUTTON_WIDTH, this.getY(), BUTTON_WIDTH, this.getHeight());
	}
}
