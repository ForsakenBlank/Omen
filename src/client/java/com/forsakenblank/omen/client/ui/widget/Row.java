package com.forsakenblank.omen.client.ui.widget;

/** Something that can be in a {@link RowList}, with a height that depends on how much room it gets. */
public interface Row {
	int heightFor(int width);
}
