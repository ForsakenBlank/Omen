package com.forsakenblank.omen.client.ui.widget;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Rows with a label on the left and something to fill in on the right. */
public class Form extends ScrollPanel {
	private static final int ROW_GAP = 4;
	private static final int LABEL_GAP = 6;

	private final List<Row> rows = new ArrayList<>();

	private record Row(@Nullable Label label, AbstractWidget widget) {
	}

	/** Uses the height that the widget has now. */
	public <W extends AbstractWidget> W row(Component label, W widget) {
		this.rows.add(new Row(this.add(new Label(label)), this.add(widget)));
		return widget;
	}

	/** Something that uses the whole width, such as a {@link Label} or a group of buttons. */
	public <W extends AbstractWidget> W wide(W widget) {
		this.rows.add(new Row(null, this.add(widget)));
		return widget;
	}

	/** Takes everything out, to fill it again. */
	public void empty() {
		this.clear();
		this.rows.clear();
	}

	@Override
	protected int arrangeContent(int width) {
		int labelWidth = width * 2 / 5;
		int y = 0;

		for (Row row : this.rows) {
			int height;

			if (row.label == null) {
				height = row.widget instanceof Label text ? text.heightFor(width) : row.widget.getHeight();
				this.place(row.widget, 0, y, width, height);
			} else {
				int labelHeight = row.label.heightFor(labelWidth - LABEL_GAP);
				height = Math.max(labelHeight, row.widget.getHeight());
				this.place(row.label, 0, y + (height - labelHeight) / 2, labelWidth - LABEL_GAP, labelHeight);
				int widgetWidth = row.widget instanceof Toggle ? Toggle.WIDTH : width - labelWidth;
				this.place(row.widget, labelWidth, y + (height - row.widget.getHeight()) / 2, widgetWidth, row.widget.getHeight());
			}

			y += height + ROW_GAP;
		}

		return Math.max(0, y - ROW_GAP);
	}
}
