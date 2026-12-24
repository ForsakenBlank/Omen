package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * A text field for something that is kept on the server. What was typed is sent with Enter, or by going on to something
 * else. Escape puts the old text back.
 */
public class ValueField extends TextField {
	/** How long to keep showing what was sent while the server has not changed anything yet. */
	private static final long PATIENCE = 1500;

	private final Supplier<String> value;
	private final Change change;
	private AbstractWidget holder = this;
	/** What was in here before the player started typing. */
	private String original = "";
	/** The value on the server when something was sent. */
	private String before = "";
	private long waitUntil;

	@FunctionalInterface
	public interface Change {
		/** Checks what was typed and sends it. */
		void send(String typed) throws RefusedException;
	}

	/** @param value what is on the server now */
	public ValueField(Component label, int maxLength, Supplier<String> value, Change change) {
		super(label, maxLength);
		this.value = value;
		this.change = change;
		this.follow();
	}

	/** Clicks on all of this widget count as still being busy with the field. */
	ValueField within(AbstractWidget holder) {
		this.holder = holder;
		return this;
	}

	@Override
	public boolean staysAfterClick(double x, double y) {
		return this.holder.isMouseOver(x, y);
	}

	private void follow() {
		String now = this.value.get();
		boolean waiting = Util.getMillis() < this.waitUntil && now.equals(this.before);

		if (!this.isFocused() && !waiting && !now.equals(this.getValue())) {
			this.setQuietly(now);
		}
	}

	/** Sends what was typed. When it is wrong it gives false, and says why. */
	final boolean send() {
		String typed = this.getValue();

		if (typed.equals(this.original)) {
			return true;
		}

		try {
			this.before = this.value.get();
			this.change.send(typed);
			this.waitUntil = Util.getMillis() + PATIENCE;
			this.original = typed;
			return true;
		} catch (RefusedException e) {
			UiScreen screen = UiScreen.current();

			if (screen != null) {
				screen.notice(Text.bad(e.reason()));
			}

			return false;
		}
	}

	@Override
	public void setFocused(boolean focused) {
		boolean was = this.isFocused();
		super.setFocused(focused);

		if (!was && focused) {
			this.original = this.getValue();
		} else if (was && !focused && !this.send()) {
			this.setQuietly(this.value.get());
		}
	}

	@Override
	public boolean escape() {
		if (this.getValue().equals(this.original)) {
			return false;
		}

		this.setQuietly(this.original);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation()) {
			this.send();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.follow();
		super.renderWidget(graphics, mouseX, mouseY, delta);
	}
}
