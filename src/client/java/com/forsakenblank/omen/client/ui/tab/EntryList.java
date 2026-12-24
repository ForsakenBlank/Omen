package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.client.ui.widget.ScrollPanel;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Entries under each other. */
final class EntryList extends ScrollPanel {
	private static final int GAP = 3;

	private final Label emptyText;
	private List<EntryRow> rows = List.of();

	/** @param emptyText shown when there are no entries */
	EntryList(Component emptyText) {
		this.emptyText = new Label(emptyText).colour(Theme.textMuted());
	}

	void setRows(List<EntryRow> rows) {
		this.clear();
		this.rows = List.copyOf(rows);
		this.rows.forEach(this::add);

		if (rows.isEmpty()) {
			this.add(this.emptyText);
		}

		this.arrange();
	}

	@Override
	protected int arrangeContent(int width) {
		if (this.rows.isEmpty()) {
			int height = this.emptyText.heightFor(width);
			this.place(this.emptyText, 0, 0, width, height);
			return height;
		}

		int y = 0;

		for (EntryRow row : this.rows) {
			int height = row.heightFor(width);
			this.place(row, 0, y, width, height);
			y += height + GAP;
		}

		return y - GAP;
	}
}
