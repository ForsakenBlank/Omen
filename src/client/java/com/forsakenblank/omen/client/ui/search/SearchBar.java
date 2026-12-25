package com.forsakenblank.omen.client.ui.search;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Items;

/** Looks like a field to type in, and opens the {@link SearchPopup}. With little room it is only its icon. */
public final class SearchBar extends UiButton {
	public static final int NARROW = 18;
	public static final int MIN_WIDTH = 60;
	public static final int MAX_WIDTH = 130;

	public SearchBar(Runnable action) {
		super(Text.tr("ui.search", "Search"), action);
		this.hint(Text.tr("ui.search.hint", "Find any tool, setting, player or page (Ctrl + F)"));
	}

	@Override
	protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Area area = new Area(this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Draw.box(graphics, area, this.isHovered() ? Theme.hover() : Theme.field(), Draw.showsFocus(this) ? Theme.text() : Theme.line());
		Draw.icon(graphics, Items.SPYGLASS, area.x() + 1, area.y());

		if (area.width() > NARROW) {
			Draw.text(graphics, this.getMessage(), area.x() + NARROW + 2, area.y() + 4, area.width() - NARROW - 4, Theme.textMuted());
		}
	}
}
