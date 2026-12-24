package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** Something in a list, with an icon, a name, a line about it, and buttons. */
final class EntryRow extends Group {
	private static final int PADDING = 5;
	private static final int GAP = 3;
	private static final int TEXT_X = PADDING + Draw.ICON_SIZE + 6;
	private static final int HEIGHT = 30;
	/** With less room for the text than this, the buttons go under it. */
	private static final int MIN_TEXT_WIDTH = 110;

	private final Item icon;
	private final Component name;
	private final Component description;
	private final List<AbstractWidget> buttons = new ArrayList<>();
	private BooleanSupplier on = () -> false;
	private Supplier<@Nullable Component> state = () -> null;

	EntryRow(Item icon, Component name, Component description) {
		this.icon = icon;
		this.name = name;
		this.description = description;
	}

	/** Shows it as on while this is true. */
	EntryRow on(BooleanSupplier on) {
		this.on = on;
		return this;
	}

	/** Shown instead of the description while it is not null. */
	EntryRow state(Supplier<@Nullable Component> state) {
		this.state = state;
		return this;
	}

	EntryRow button(UiButton button) {
		return this.button(button, button.preferredWidth());
	}

	EntryRow button(AbstractWidget button, int width) {
		button.setWidth(width);
		this.buttons.add(this.add(button));
		return this;
	}

	private int buttonsWidth() {
		return this.buttons.stream().mapToInt(button -> button.getWidth() + GAP).sum();
	}

	private boolean isNarrow(int width) {
		return width - TEXT_X - this.buttonsWidth() - PADDING < MIN_TEXT_WIDTH;
	}

	int heightFor(int width) {
		return this.isNarrow(width) ? HEIGHT + UiButton.HEIGHT + 2 : HEIGHT;
	}

	@Override
	protected void arrange() {
		int x = this.getRight() - PADDING - this.buttonsWidth() + GAP;
		int y = this.isNarrow(this.getWidth()) ? this.getY() + HEIGHT - 3 : this.getY() + (HEIGHT - UiButton.HEIGHT) / 2;

		for (AbstractWidget button : this.buttons) {
			put(button, x, y, button.getWidth(), UiButton.HEIGHT);
			x += button.getWidth() + GAP;
		}
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Area area = this.area();
		boolean isOn = this.on.getAsBoolean();
		Draw.box(graphics, area, Theme.panel(), isOn ? Theme.accent() : Theme.line());
		Draw.icon(graphics, this.icon, area.x() + PADDING, area.y() + (HEIGHT - Draw.ICON_SIZE) / 2);

		int textX = area.x() + TEXT_X;
		int textWidth = area.right() - PADDING - textX - (this.isNarrow(area.width()) ? 0 : this.buttonsWidth());
		Component now = this.state.get();
		Draw.text(graphics, this.name, textX, area.y() + 6, textWidth, Theme.text());
		Draw.text(graphics, now == null ? this.description : now, textX, area.y() + 17, textWidth, isOn ? Theme.accent() : Theme.textMuted());

		if (this.isHovered() && new Area(area.x(), area.y(), textX - area.x() + textWidth, HEIGHT).contains(mouseX, mouseY)) {
			Component all = Component.empty().append(this.name).append("\n").append(Text.muted(this.description));
			graphics.setTooltipForNextFrame(Draw.font(), Draw.font().split(all, 190), mouseX, mouseY);
		}
	}
}
