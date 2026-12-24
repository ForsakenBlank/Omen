package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Picture;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.Scroller;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Picks something from a list with a search field. */
public class PickPopup<T> extends Popup {
	private static final int WIDTH = 250;
	private static final int HEIGHT = 190;
	private static final int ROW_HEIGHT = 20;
	private static final int GAP = 4;
	private static final int MAX_SEARCH_LENGTH = 50;

	protected final TextField search = this.add(new TextField(Text.tr("ui.search", "Search"), MAX_SEARCH_LENGTH).placeholder(Text.tr("ui.search", "Search")));
	private final Consumer<T> onPick;
	private final ChoiceList list;
	private List<Choice<T>> all = List.of();
	private List<Choice<T>> found = List.of();
	private String searched = "";

	/** @param searchText what can be searched for, in lower case */
	public record Choice<T>(T value, Component name, String searchText, Picture picture) {
		/** @param id also found when searching */
		public static <T> Choice<T> of(T value, Component name, String id, Picture picture) {
			return new Choice<>(value, name, (name.getString() + " " + id).toLowerCase(Locale.ROOT), picture);
		}
	}

	/** @param grid only shows the pictures, with the name when pointing at one */
	public PickPopup(Component title, boolean grid, List<Choice<T>> choices, Consumer<T> onPick) {
		super(title, WIDTH);
		this.onPick = onPick;
		this.list = this.add(new ChoiceList(grid));
		this.setChoices(choices);
		this.search.onEdit(this::search);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	protected final void setChoices(List<Choice<T>> choices) {
		this.all = choices;
		this.find();
	}

	private void search() {
		String text = this.search.getValue().trim().toLowerCase(Locale.ROOT);

		// Moving the cursor also counts as an edit.
		if (!text.equals(this.searched)) {
			this.searched = text;
			this.find();
		}
	}

	private void find() {
		List<String> words = List.of(this.searched.split("\\s+"));
		this.found = this.all.stream().filter(choice -> words.stream().allMatch(choice.searchText::contains)).toList();
		this.list.setEntries(this.found);
	}

	protected final void pick(T value) {
		this.close();
		this.onPick.accept(value);
	}

	/** Enter takes the first one that was found. */
	@Override
	protected void confirm() {
		if (!this.searched.isEmpty() && !this.found.isEmpty()) {
			this.pick(this.found.getFirst().value);
		}
	}

	@Override
	protected void opened() {
		this.setFocused(this.search);
	}

	@Override
	protected int contentHeight(int width) {
		return HEIGHT;
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.search, area.x(), area.y(), area.width(), UiButton.HEIGHT);
		Group.put(this.list, area.cutTop(UiButton.HEIGHT + GAP));
	}

	private final class ChoiceList extends ListView<Choice<T>> {
		private final boolean grid;

		private ChoiceList(boolean grid) {
			super(ROW_HEIGHT, Choice::name, choice -> PickPopup.this.pick(choice.value));
			this.grid = grid;
		}

		@Override
		protected int columns() {
			return this.grid ? Math.max(1, (this.getWidth() - Scroller.BAR_WIDTH) / ROW_HEIGHT) : 1;
		}

		@Override
		protected @Nullable Component hint(Choice<T> choice) {
			return this.grid ? choice.name : null;
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, Choice<T> choice, Area area, boolean pointed) {
			drawRow(graphics, area, pointed);
			int y = area.y() + (area.height() - Draw.ICON_SIZE) / 2;

			if (this.grid) {
				choice.picture.draw(graphics, area.x() + (area.width() - Draw.ICON_SIZE) / 2, y);
			} else {
				choice.picture.draw(graphics, area.x() + 2, y);
				int textX = area.x() + Draw.ICON_SIZE + 7;
				Draw.text(graphics, choice.name, textX, area.y() + 6, area.right() - textX - 4, Theme.text());
			}
		}
	}
}
