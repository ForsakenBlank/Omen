package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;

import org.jspecify.annotations.Nullable;

/** A widget made of other widgets. Give it a place with {@link #put}, which also places what is in it. */
public abstract class Group extends AbstractWidget implements ContainerEventHandler {
	private final List<AbstractWidget> children = new ArrayList<>();
	private @Nullable GuiEventListener focused;
	private boolean dragging;

	protected Group() {
		super(0, 0, 0, 0, CommonComponents.EMPTY);
	}

	protected final <W extends AbstractWidget> W add(W widget) {
		this.children.add(widget);
		return widget;
	}

	protected final void remove(AbstractWidget widget) {
		if (this.focused == widget) {
			this.setFocused((GuiEventListener) null);
		}

		this.children.remove(widget);
	}

	/** Puts other widgets in here. The ones that stay keep the keyboard. */
	protected final void setChildren(List<? extends AbstractWidget> widgets) {
		if (this.focused != null && !widgets.contains(this.focused)) {
			this.setFocused((GuiEventListener) null);
		}

		this.children.clear();
		this.children.addAll(widgets);
	}

	/** Makes a widget usable or not, with everything that is in it. */
	public static void enable(AbstractWidget widget, boolean usable) {
		// The keyboard always skips text.
		if (widget instanceof Label) {
			return;
		}

		widget.active = usable;

		if (widget instanceof TextField field) {
			field.setEditable(usable);
		} else if (widget instanceof Group group) {
			group.children.forEach(child -> enable(child, usable));
		}
	}

	protected final void clear() {
		this.setFocused((GuiEventListener) null);
		this.children.clear();
	}

	@Override
	public final List<AbstractWidget> children() {
		return Collections.unmodifiableList(this.children);
	}

	/** Gives everything in here its place, with {@link #put}. */
	protected abstract void arrange();

	public static void put(AbstractWidget widget, int x, int y, int width, int height) {
		widget.setRectangle(width, height, x, y);

		if (widget instanceof Group group) {
			group.arrange();
		}
	}

	public static void put(AbstractWidget widget, Area area) {
		put(widget, area.x(), area.y(), area.width(), area.height());
	}

	public final Area area() {
		return new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
	}

	/** Once per game tick while it is on screen. */
	public void tick() {
		for (AbstractWidget child : List.copyOf(this.children)) {
			if (child instanceof Group group) {
				group.tick();
			}
		}
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.drawBack(graphics, mouseX, mouseY);

		for (AbstractWidget child : this.children) {
			child.render(graphics, mouseX, mouseY, delta);
		}
	}

	/** Draws what is behind the widgets. */
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
	}

	@Override
	public final boolean isDragging() {
		return this.dragging;
	}

	@Override
	public final void setDragging(boolean dragging) {
		this.dragging = dragging;
	}

	@Override
	public final @Nullable GuiEventListener getFocused() {
		return this.focused;
	}

	@Override
	public void setFocused(@Nullable GuiEventListener listener) {
		if (this.focused != listener) {
			if (this.focused != null) {
				this.focused.setFocused(false);
			}

			if (listener != null) {
				listener.setFocused(true);
			}

			this.focused = listener;
		}
	}

	@Override
	public final boolean isFocused() {
		return this.focused != null;
	}

	/** Losing focus counts for everything in here. What gets it is chosen by {@link #setFocused(GuiEventListener)}. */
	@Override
	public final void setFocused(boolean focused) {
		if (!focused) {
			this.setFocused((GuiEventListener) null);
		}
	}

	@Override
	public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return this.isActive() ? ContainerEventHandler.super.nextFocusPath(event) : null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return this.isActive() && ContainerEventHandler.super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return ContainerEventHandler.super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double byX, double byY) {
		return ContainerEventHandler.super.mouseDragged(event, byX, byY);
	}

	@Override
	public Collection<? extends NarratableEntry> getNarratables() {
		return this.children.stream().flatMap(child -> child.getNarratables().stream()).toList();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
