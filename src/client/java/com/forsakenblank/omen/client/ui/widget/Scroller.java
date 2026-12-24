package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Remembers how far something is scrolled, and is the bar next to it. Used by everything that scrolls. */
public final class Scroller {
	/** The room to keep free for the bar. */
	public static final int BAR_WIDTH = 5;
	private static final int THUMB_WIDTH = 3;
	private static final int MIN_THUMB = 12;
	private static final double WHEEL_STEP = 24;

	private Area view = Area.NOTHING;
	private int content;
	private double offset;
	private boolean held;
	private double grabbedAt;

	/** @param content the height of everything together */
	public void resize(Area view, int content) {
		this.view = view;
		this.content = content;
		this.moveTo(this.offset);
	}

	public int offset() {
		return (int) this.offset;
	}

	private int max() {
		return Math.max(0, this.content - this.view.height());
	}

	public boolean needed() {
		return this.max() > 0;
	}

	public boolean atEnd() {
		return this.offset >= this.max() - 1;
	}

	public void toEnd() {
		this.offset = this.max();
	}

	public void moveTo(double offset) {
		this.offset = Mth.clamp(offset, 0, this.max());
	}

	public void moveBy(double amount) {
		this.moveTo(this.offset + amount);
	}

	/** Scrolls as little as possible to show this part. */
	public void reveal(int top, int bottom) {
		if (top < this.offset) {
			this.moveTo(top);
		} else if (bottom > this.offset + this.view.height()) {
			this.moveTo(bottom - this.view.height());
		}
	}

	public boolean wheel(double amount) {
		if (!this.needed()) {
			return false;
		}

		this.moveBy(-amount * WHEEL_STEP);
		return true;
	}

	/** Gives true when the bar was clicked. Call {@code drag} and {@code release} afterwards. */
	public boolean press(double x, double y) {
		if (!this.needed() || x < this.view.right() - BAR_WIDTH || !this.view.contains(x, y)) {
			return false;
		}

		this.held = true;
		double thumb = y - this.thumbTop();
		this.grabbedAt = thumb >= 0 && thumb < this.thumbHeight() ? thumb : this.thumbHeight() / 2.0;
		this.drag(y);
		return true;
	}

	public boolean held() {
		return this.held;
	}

	public void drag(double y) {
		int room = this.view.height() - this.thumbHeight();

		if (room > 0) {
			this.moveTo((y - this.grabbedAt - this.view.y()) / room * this.max());
		}
	}

	public void release() {
		this.held = false;
	}

	private int thumbHeight() {
		return Math.min(this.view.height(), Math.max(MIN_THUMB, this.view.height() * this.view.height() / Math.max(1, this.content)));
	}

	private int thumbTop() {
		return this.view.y() + (int) ((this.view.height() - this.thumbHeight()) * this.offset / Math.max(1, this.max()));
	}

	public void draw(GuiGraphics graphics) {
		if (this.needed()) {
			int left = this.view.right() - THUMB_WIDTH;
			graphics.fill(left, this.view.y(), this.view.right(), this.view.bottom(), Theme.field());
			graphics.fill(left, this.thumbTop(), this.view.right(), this.thumbTop() + this.thumbHeight(), this.held ? Theme.accent() : Theme.hover());
		}
	}
}
