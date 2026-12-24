package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Picks any Minecraft item from a list with a search field. Nobody is given the item. */
public final class ItemPopup extends Popup {
	private static final int WIDTH = 250;
	private static final int HEIGHT = 190;
	private static final int CELL = 20;
	private static final int GAP = 4;

	private final List<Entry> all;
	private final TextField search = this.add(new TextField(Text.tr("ui.search", "Search"), 50).placeholder(Text.tr("ui.search", "Search")));
	private final Grid grid;
	private String searched = "";

	/** @param searchText the name and ID in lower case */
	private record Entry(Item item, Component name, String searchText) {
	}

	public ItemPopup(Consumer<Item> onPick) {
		super(Text.tr("ui.item.title", "Pick an icon"), WIDTH);
		this.all = BuiltInRegistries.ITEM.stream()
			.filter(item -> item != Items.AIR)
			.map(item -> {
				Component name = new ItemStack(item).getHoverName();
				return new Entry(item, name, (name.getString() + " " + BuiltInRegistries.ITEM.getKey(item)).toLowerCase(Locale.ROOT));
			})
			.toList();
		this.grid = this.add(new Grid(entry -> {
			this.close();
			onPick.accept(entry.item);
		}));
		this.grid.setEntries(this.all);
		this.search.onEdit(this::search);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	private void search() {
		String text = this.search.getValue().trim().toLowerCase(Locale.ROOT);

		// Moving the cursor also counts as an edit.
		if (!text.equals(this.searched)) {
			this.searched = text;
			String[] words = text.split("\\s+");
			this.grid.setEntries(this.all.stream().filter(entry -> containsAll(entry.searchText, words)).toList());
		}
	}

	private static boolean containsAll(String text, String[] words) {
		for (String word : words) {
			if (!text.contains(word)) {
				return false;
			}
		}

		return true;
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
		Group.put(this.grid, area.cutTop(UiButton.HEIGHT + GAP));
	}

	private static final class Grid extends ListView<Entry> {
		private Grid(Consumer<Entry> onPick) {
			super(CELL, Entry::name, onPick);
		}

		@Override
		protected int columns() {
			return Math.max(1, (this.getWidth() - Scroller.BAR_WIDTH) / CELL);
		}

		@Override
		protected @Nullable Component hint(Entry entry) {
			return entry.name;
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, Entry entry, Area area, boolean pointed) {
			drawRow(graphics, area, pointed);
			Draw.icon(graphics, entry.item, area.x() + (area.width() - Draw.ICON_SIZE) / 2, area.y() + (area.height() - Draw.ICON_SIZE) / 2);
		}
	}
}
