package com.forsakenblank.omen.client.ui.layer;

import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Suggester;
import com.forsakenblank.omen.client.ui.widget.TextField;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import org.jspecify.annotations.Nullable;

/** One layer of a {@link UiScreen}: the screen itself, or a popup or menu on top of it. Only the top one can be used. */
public abstract class Layer extends AbstractContainerEventHandler {
	private final List<AbstractWidget> widgets = new ArrayList<>();
	private int screenWidth;
	private int screenHeight;

	protected final <W extends AbstractWidget> W add(W widget) {
		this.widgets.add(widget);
		return widget;
	}

	protected final void remove(AbstractWidget widget) {
		if (this.getFocused() == widget) {
			this.setFocused(null);
		}

		this.widgets.remove(widget);
	}

	@Override
	public final List<AbstractWidget> children() {
		return Collections.unmodifiableList(this.widgets);
	}

	/** Minecraft gives the focus to what was clicked, also when the click just took it away from here. */
	@Override
	public void setFocused(@Nullable GuiEventListener listener) {
		if (listener == null || this.widgets.contains(listener)) {
			super.setFocused(listener);
		}
	}

	/** Gives everything its place. */
	protected abstract void arrange(int width, int height);

	final void resize(int width, int height) {
		this.screenWidth = width;
		this.screenHeight = height;
		this.arrange(width, height);
	}

	/** Gives everything its place again, after something changed. */
	public final void rearrange() {
		if (this.screenWidth > 0) {
			this.arrange(this.screenWidth, this.screenHeight);
		}
	}

	/** Draws what is behind the widgets. */
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
	}

	final void draw(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.drawBack(graphics, mouseX, mouseY);

		for (AbstractWidget widget : this.widgets) {
			widget.render(graphics, mouseX, mouseY, delta);
		}

		Suggester suggester = this.suggester();

		if (suggester != null) {
			graphics.nextStratum();
			suggester.draw(graphics, mouseX, mouseY);
		}
	}

	/** Once per game tick. */
	protected void tick() {
		for (AbstractWidget widget : List.copyOf(this.widgets)) {
			if (widget instanceof Group group) {
				group.tick();
			}
		}
	}

	/** Called once when it opens. A popup with a text field puts the cursor in it here. */
	protected void opened() {
	}

	/** Menus close when something else is clicked. */
	protected boolean isMenu() {
		return false;
	}

	/** If this point is on this layer, and not beside it. */
	protected boolean covers(double x, double y) {
		return true;
	}

	/** Escape was pressed. Gives false when there is nothing to do first, so that this layer closes. */
	protected boolean escape() {
		TextField field = this.typingIn();
		return field != null && (field.suggester() != null && field.suggester().hide() || field.escape());
	}

	/** If every key belongs to this layer now, also those that do something everywhere else. */
	public boolean takesAllKeys() {
		return false;
	}

	/** Puts the cursor in a text field, wherever it is in this layer. */
	protected final void focus(GuiEventListener... path) {
		ContainerEventHandler container = this;

		for (GuiEventListener listener : path) {
			container.setFocused(listener);

			if (listener instanceof ContainerEventHandler next) {
				container = next;
			}
		}
	}

	/** The text field that the player is typing in. */
	public final @Nullable TextField typingIn() {
		GuiEventListener focused = this.getFocused();

		while (focused instanceof ContainerEventHandler container) {
			focused = container.getFocused();
		}

		return focused instanceof TextField field && field.canConsumeInput() ? field : null;
	}

	private @Nullable Suggester suggester() {
		TextField field = this.typingIn();
		return field == null ? null : field.suggester();
	}

	/** Everything on the screen belongs to the top layer. */
	@Override
	public boolean isMouseOver(double x, double y) {
		return true;
	}

	/** The arrow keys look for widgets from the sides of this. */
	@Override
	public ScreenRectangle getRectangle() {
		return new ScreenRectangle(0, 0, this.screenWidth, this.screenHeight);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		Suggester suggester = this.suggester();

		if (suggester != null && suggester.mouseClicked(event, this.screenWidth, this.screenHeight)) {
			return true;
		}

		TextField field = this.typingIn();

		if (field != null && !field.staysAfterClick(event.x(), event.y())) {
			this.setFocused(null);
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double byX, double byY) {
		Suggester suggester = this.suggester();
		return suggester != null && suggester.mouseScrolled(x, y, byY, this.screenWidth, this.screenHeight) || super.mouseScrolled(x, y, byX, byY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		Suggester suggester = this.suggester();
		return suggester != null && suggester.keyPressed(event) || super.keyPressed(event);
	}
}
