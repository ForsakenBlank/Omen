package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.util.Mth;

/**
 * The list of suggestions of a {@link TextField}. Tab fills one in, the arrow keys choose. It lies over everything, so
 * the layer draws it and gives it the keys and clicks first.
 */
public final class Suggester {
	private static final int MAX_ROWS = 8;
	private static final int ROW_HEIGHT = 11;
	private static final int PADDING = 3;

	private final TextField field;
	private final Source source;
	private final boolean whenEmpty;
	private List<Suggestion> shown = List.of();
	/** The text that the suggestions are for. */
	private String typed = "";
	private int selected;
	private int firstRow;
	/** Fewer than usual when there is little room. */
	private int visibleRows = MAX_ROWS;
	/** One was filled in, so the next Tab takes the one after it. */
	private boolean filledIn;
	private boolean filling;
	private int requests;
	private int lastMouseX;
	private int lastMouseY;

	Suggester(TextField field, Source source, boolean whenEmpty) {
		this.field = field;
		this.source = source;
		this.whenEmpty = whenEmpty;
		field.onEdit(this::edited);
	}

	@FunctionalInterface
	public interface Source {
		CompletableFuture<Suggestions> suggest(String text, int cursor);
	}

	private void edited() {
		if (!this.filling) {
			this.hide();

			if (this.field.isFocused()) {
				this.ask();
			}
		}
	}

	void focusChanged(boolean focused) {
		this.hide();

		if (focused && this.whenEmpty && this.field.getValue().isEmpty()) {
			this.ask();
		}
	}

	/** Looks for suggestions for what is typed now. */
	public void ask() {
		String text = this.field.getValue();

		if (text.isBlank() && !this.whenEmpty) {
			return;
		}

		int request = ++this.requests;
		this.source.suggest(text, this.field.getCursorPosition()).thenAccept(suggestions -> {
			// An answer from the server can come after more was typed.
			if (request == this.requests) {
				this.show(text, suggestions);
			}
		});
	}

	private void show(String text, Suggestions suggestions) {
		if (suggestions.isEmpty()) {
			return;
		}

		String word = suggestions.getRange().get(text).toLowerCase(Locale.ROOT);
		List<Suggestion> fitting = new ArrayList<>();
		List<Suggestion> others = new ArrayList<>();

		for (Suggestion suggestion : suggestions.getList()) {
			(suggestion.getText().toLowerCase(Locale.ROOT).startsWith(word) ? fitting : others).add(suggestion);
		}

		fitting.addAll(others);
		this.typed = text;
		this.shown = fitting;
		this.filledIn = false;
		this.firstRow = 0;
		this.select(0);
	}

	/** Gives true when there was something to hide. */
	public boolean hide() {
		boolean wasOpen = this.isOpen();
		this.requests++;
		this.shown = List.of();
		this.field.setSuggestion(null);
		return wasOpen;
	}

	public boolean isOpen() {
		return !this.shown.isEmpty();
	}

	private void select(int index) {
		this.selected = Math.floorMod(index, this.shown.size());
		this.firstRow = Mth.clamp(this.firstRow, this.selected - this.visibleRows + 1, this.selected);
		String result = this.shown.get(this.selected).apply(this.typed);
		String now = this.field.getValue();
		this.field.setSuggestion(result.startsWith(now) ? result.substring(now.length()) : null);
	}

	private void fillIn() {
		Suggestion suggestion = this.shown.get(this.selected);
		this.filling = true;
		this.field.setValue(suggestion.apply(this.typed));
		this.field.moveCursorTo(suggestion.getRange().getStart() + suggestion.getText().length(), false);
		this.filling = false;
		this.filledIn = true;
		this.select(this.selected);
	}

	public boolean keyPressed(KeyEvent event) {
		if (!this.isOpen()) {
			return false;
		}

		if (event.isUp() || event.isDown()) {
			this.select(this.selected + (event.isUp() ? -1 : 1));
			this.filledIn = false;
			return true;
		}

		if (event.isCycleFocus()) {
			if (this.filledIn) {
				this.select(this.selected + (event.hasShiftDown() ? -1 : 1));
			}

			this.fillIn();
			return true;
		}

		return false;
	}

	/** Under the field, or above it when there is more room there. */
	private Area area(int screenWidth, int screenHeight) {
		int below = screenHeight - this.field.getBottom();
		boolean above = below < Math.min(this.shown.size(), MAX_ROWS) * ROW_HEIGHT + 4 && this.field.getY() > below;
		int room = (above ? this.field.getY() : below) - 4;
		int rows = Math.max(1, Math.min(room / ROW_HEIGHT, Math.min(this.shown.size(), MAX_ROWS)));
		int width = 0;

		for (Suggestion suggestion : this.shown) {
			width = Math.max(width, Draw.font().width(suggestion.getText()));
		}

		width = Math.min(width + 2 * PADDING, screenWidth - 4);
		int start = this.shown.getFirst().getRange().getStart();
		int textX = this.field.getX() + 4 + Draw.font().width(this.typed.substring(0, Math.min(start, this.typed.length())));
		int x = Mth.clamp(Math.min(textX, this.field.getRight() - width) - PADDING, 2, Math.max(2, screenWidth - 2 - width));
		int height = rows * ROW_HEIGHT;
		return new Area(x, above ? this.field.getY() - 1 - height : this.field.getBottom() + 1, width, height);
	}

	public boolean mouseClicked(MouseButtonEvent event, int screenWidth, int screenHeight) {
		if (!this.isOpen()) {
			return false;
		}

		Area area = this.area(screenWidth, screenHeight);

		if (!area.contains(event.x(), event.y())) {
			this.hide();
			return false;
		}

		this.select(this.firstRow + (int) (event.y() - area.y()) / ROW_HEIGHT);
		this.fillIn();
		return true;
	}

	public boolean mouseScrolled(double x, double y, double amount, int screenWidth, int screenHeight) {
		if (!this.isOpen()) {
			return false;
		}

		Area area = this.area(screenWidth, screenHeight);

		if (!area.contains(x, y)) {
			return false;
		}

		this.firstRow = Mth.clamp(this.firstRow - (int) Math.signum(amount), 0, Math.max(0, this.shown.size() - this.visibleRows));
		return true;
	}

	public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
		boolean moved = mouseX != this.lastMouseX || mouseY != this.lastMouseY;
		this.lastMouseX = mouseX;
		this.lastMouseY = mouseY;

		if (!this.isOpen()) {
			return;
		}

		Area area = this.area(graphics.guiWidth(), graphics.guiHeight());
		int rows = area.height() / ROW_HEIGHT;

		if (rows != this.visibleRows) {
			this.visibleRows = rows;
			this.select(this.selected);
		}

		Draw.box(graphics, new Area(area.x() - 1, area.y() - 1, area.width() + 2, area.height() + 2), Theme.popup(), Theme.line());

		for (int row = 0; row < rows && this.firstRow + row < this.shown.size(); row++) {
			int index = this.firstRow + row;
			int y = area.y() + row * ROW_HEIGHT;
			boolean pointed = new Area(area.x(), y, area.width(), ROW_HEIGHT).contains(mouseX, mouseY);

			if (pointed && moved) {
				this.select(index);
			}

			if (index == this.selected) {
				graphics.fill(area.x(), y, area.right(), y + ROW_HEIGHT, Theme.accentSoft());
			}

			Suggestion suggestion = this.shown.get(index);
			Draw.text(graphics, Component.literal(suggestion.getText()), area.x() + PADDING, y + 2, area.width() - 2 * PADDING,
				index == this.selected ? Theme.text() : Theme.textMuted());

			if (pointed && suggestion.getTooltip() != null) {
				graphics.setTooltipForNextFrame(Draw.font(), ComponentUtils.fromMessage(suggestion.getTooltip()), mouseX, mouseY);
			}
		}
	}
}
