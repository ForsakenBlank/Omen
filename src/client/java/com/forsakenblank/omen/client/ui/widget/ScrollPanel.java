package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;

import org.jspecify.annotations.Nullable;

/** A group that scrolls when there is more in it than fits. */
public abstract class ScrollPanel extends Group {
	protected final Scroller scroller = new Scroller();
	/** Where everything is, counted from the top of the content. */
	private final Map<AbstractWidget, Area> places = new HashMap<>();
	private int contentHeight;

	/** Gives everything a place with {@link #place}. Gives the height of everything together. */
	protected abstract int arrangeContent(int width);

	protected final void place(AbstractWidget widget, int x, int y, int width, int height) {
		this.places.put(widget, new Area(x, y, width, height));
	}

	/** The height it would need to show everything without scrolling. */
	public final int heightFor(int width) {
		return this.arrangeContent(width - Scroller.BAR_WIDTH);
	}

	/** Also call this after adding or removing widgets. */
	@Override
	public final void arrange() {
		this.places.clear();
		this.contentHeight = this.arrangeContent(this.getWidth() - Scroller.BAR_WIDTH);
		this.scroller.resize(this.area(), this.contentHeight);
		this.moveChildren();
	}

	private void moveChildren() {
		this.places.forEach((widget, place) ->
			put(widget, this.getX() + place.x(), this.getY() + place.y() - this.scroller.offset(), place.width(), place.height()));
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
		super.renderWidget(graphics, mouseX, mouseY, delta);
		graphics.disableScissor();
		this.scroller.draw(graphics);
	}

	@Override
	public Optional<GuiEventListener> getChildAt(double x, double y) {
		return this.isMouseOver(x, y) ? super.getChildAt(x, y) : Optional.empty();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && this.scroller.press(event.x(), event.y())) {
			this.moveChildren();
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double byX, double byY) {
		if (this.scroller.held()) {
			this.scroller.drag(event.y());
			this.moveChildren();
			return true;
		}

		return super.mouseDragged(event, byX, byY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.scroller.release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double byX, double byY) {
		return super.mouseScrolled(x, y, byX, byY) || this.scrollBy(byY);
	}

	private boolean scrollBy(double amount) {
		boolean scrolled = this.scroller.wheel(amount);
		this.moveChildren();
		return scrolled;
	}

	/** Moves the content by this many pixels. */
	protected final void moveBy(double amount) {
		this.scroller.moveBy(amount);
		this.moveChildren();
	}

	/** Scrolls until this widget can be seen. */
	public final void reveal(AbstractWidget widget) {
		Area place = this.places.get(widget);

		if (place != null) {
			this.scroller.reveal(place.y(), place.bottom());
			this.moveChildren();
		}
	}

	@Override
	public void setFocused(@Nullable GuiEventListener listener) {
		super.setFocused(listener);

		if (listener instanceof AbstractWidget widget && this.places.containsKey(widget) && Minecraft.getInstance().getLastInputType().isKeyboard()) {
			Area place = this.places.get(widget);
			this.scroller.reveal(place.y(), place.bottom());
			this.moveChildren();
		}
	}
}
