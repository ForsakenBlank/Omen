package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.Row;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The places of a recipe with an arrow to what it makes, like in a crafting table. */
final class RecipeGrid extends Group implements Row {
	private static final int CELL = 22;
	private static final int PADDING = 6;
	private static final int ARROW = 34;

	private final int columns;
	private final List<Place> places = new ArrayList<>();
	private final Place result;

	/** What is shown in a place. {@code count} is only drawn when there is more than one. */
	record Shown(Picture picture, Component name, int count) {
	}

	/**
	 * @param count  1, or 9 for a crafting grid
	 * @param shown  what is in a place now, by its number. Null for an empty one
	 * @param onPick a place was pressed, and where it is on the screen
	 */
	RecipeGrid(int count, IntFunction<@Nullable Shown> shown, Supplier<@Nullable Shown> result, ObjIntConsumer<Area> onPick, Consumer<Area> onPickResult) {
		this.columns = count == 1 ? 1 : 3;

		for (int i = 0; i < count; i++) {
			int place = i;
			this.places.add(this.add(new Place(Text.tr("ui.own_recipe.place", "Empty. Press to pick what goes here."), () -> shown.apply(place), area -> onPick.accept(area, place))));
		}

		this.result = this.add(new Place(Text.tr("ui.own_recipe.result_place", "Press to pick what it makes."), result, onPickResult));
	}

	@Override
	public int heightFor(int width) {
		return this.places.size() / this.columns * CELL + 2 * PADDING;
	}

	private int startX() {
		return this.getX() + (this.getWidth() - (this.columns + 1) * CELL - ARROW) / 2;
	}

	@Override
	protected void arrange() {
		for (int i = 0; i < this.places.size(); i++) {
			put(this.places.get(i), this.startX() + i % this.columns * CELL, this.getY() + PADDING + i / this.columns * CELL, CELL - 2, CELL - 2);
		}

		put(this.result, this.startX() + this.columns * CELL + ARROW, this.getY() + (this.getHeight() - CELL + 2) / 2, CELL - 2, CELL - 2);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.box(graphics, this.area(), Theme.panel(), Theme.line());
		int middle = this.getY() + this.getHeight() / 2;
		int left = this.startX() + this.columns * CELL + 4;
		int right = this.startX() + this.columns * CELL + ARROW - 6;
		graphics.fill(left, middle - 1, right - 4, middle + 1, Theme.textMuted());

		for (int step = 0; step < 5; step++) {
			graphics.fill(right - 5 + step, middle - 5 + step, right - 4 + step, middle + 5 - step, Theme.textMuted());
		}
	}

	private static final class Place extends AbstractButton {
		private final Supplier<@Nullable Shown> shown;
		private final Consumer<Area> onPick;

		private Place(Component empty, Supplier<@Nullable Shown> shown, Consumer<Area> onPick) {
			super(0, 0, CELL, CELL, empty);
			this.shown = shown;
			this.onPick = onPick;
		}

		@Override
		public boolean shouldTakeFocusAfterInteraction() {
			return false;
		}

		@Override
		public void onPress(InputWithModifiers input) {
			this.onPick.accept(new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight()));
		}

		@Override
		protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
			Shown now = this.shown.get();
			Draw.box(graphics, area, this.isHovered() ? Theme.hover() : Theme.field(), Draw.showsFocus(this) ? Theme.text() : Theme.line());

			if (now != null) {
				now.picture.draw(graphics, area.x() + (area.width() - Draw.ICON_SIZE) / 2, area.y() + (area.height() - Draw.ICON_SIZE) / 2);

				if (now.count > 1) {
					graphics.nextStratum();
					Draw.rightText(graphics, Text.plain(String.valueOf(now.count)), area.right(), area.bottom() - Draw.TEXT_HEIGHT, area.width(), Theme.text());
				}
			}

			if (this.isHovered()) {
				graphics.setTooltipForNextFrame(Draw.font(), Draw.font().split(now == null ? this.getMessage() : now.name, 190), mouseX, mouseY);
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}
}
