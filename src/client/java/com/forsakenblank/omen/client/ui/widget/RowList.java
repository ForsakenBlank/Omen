package com.forsakenblank.omen.client.ui.widget;

import com.forsakenblank.omen.client.ui.Theme;

import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** Rows under each other, each as high as it needs to be. */
public final class RowList extends ScrollPanel {
	private static final int GAP = 3;

	private final Label emptyText;
	private List<AbstractWidget> rows;

	/** @param emptyText shown when there are no rows */
	public RowList(Component emptyText) {
		this.emptyText = this.add(new Label(emptyText).colour(Theme.textMuted()));
		this.rows = List.of(this.emptyText);
	}

	/** Shows these rows. What is a {@link Row} says how high it is, and everything else keeps the height it has. */
	public void setRows(List<? extends AbstractWidget> rows) {
		this.rows = rows.isEmpty() ? List.of(this.emptyText) : List.copyOf(rows);
		this.setChildren(this.rows);
		this.arrange();
	}

	/** Makes all rows usable or not. */
	public void enableRows(boolean usable) {
		this.rows.forEach(row -> enable(row, usable));
	}

	@Override
	protected int arrangeContent(int width) {
		int y = 0;

		for (AbstractWidget row : this.rows) {
			int height = row instanceof Row sized ? sized.heightFor(width) : row.getHeight();
			this.place(row, 0, y, width, height);
			y += height + GAP;
		}

		return y - GAP;
	}
}
