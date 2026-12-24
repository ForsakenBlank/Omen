package com.forsakenblank.omen.client.ui.layer;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.Scroller;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** A menu that opens at the mouse, or under a dropdown. */
public final class Menu extends Layer {
	private static final int ROW_HEIGHT = 14;
	private static final int PADDING = 6;
	private static final int MARK_WIDTH = 8;
	private static final int MIN_WIDTH = 60;
	private static final int MARGIN = 2;

	private final List<MenuItem> items;
	private final int wantedX;
	private final int wantedY;
	/** Where the left side goes when it does not fit to the right. */
	private final int otherX;
	private final int minWidth;
	private final ItemList list = this.add(new ItemList());
	private Area area = Area.NOTHING;

	private Menu(List<MenuItem> items, int x, int y, int otherX, int minWidth) {
		this.items = items;
		this.wantedX = x;
		this.wantedY = y;
		this.otherX = otherX;
		this.minWidth = minWidth;
		this.list.setEntries(items);
	}

	public static void open(List<MenuItem> items, double x, double y) {
		UiScreen.show(new Menu(items, (int) x, (int) y, (int) x, MIN_WIDTH));
	}

	/** Opens under a widget and is at least as wide. */
	public static void openUnder(List<MenuItem> items, Area widget) {
		UiScreen.show(new Menu(items, widget.x(), widget.bottom(), widget.right(), widget.width()));
	}

	@Override
	protected void arrange(int screenWidth, int screenHeight) {
		int widest = 0;

		for (MenuItem item : this.items) {
			widest = Math.max(widest, Draw.font().width(item.label()));
		}

		int width = Math.min(Math.max(this.minWidth, widest + MARK_WIDTH * 2 + 2 * PADDING + Scroller.BAR_WIDTH), screenWidth - 2 * MARGIN);
		int height = Math.min(this.items.size() * ROW_HEIGHT + 2, screenHeight - 2 * MARGIN);
		int x = this.wantedX + width <= screenWidth - MARGIN ? this.wantedX : this.otherX - width;
		int y = Math.min(this.wantedY, screenHeight - MARGIN - height);
		this.area = new Area(Math.clamp(x, MARGIN, Math.max(MARGIN, screenWidth - MARGIN - width)), Math.max(MARGIN, y), width, height);
		Area inner = this.area.inset(1);
		this.list.setRectangle(inner.width(), inner.height(), inner.x(), inner.y());
	}

	@Override
	protected void opened() {
		this.setFocused(this.list);
	}

	@Override
	protected void drawBack(GuiGraphics graphics, int mouseX, int mouseY) {
		Draw.box(graphics, this.area, Theme.popup(), Theme.line());
	}

	@Override
	protected boolean isMenu() {
		return true;
	}

	@Override
	protected boolean covers(double x, double y) {
		return this.area.contains(x, y);
	}

	private void pick(MenuItem item) {
		if (item.submenu().isEmpty()) {
			UiScreen.closeMenus();
			item.action().run();
			return;
		}

		Area row = this.list.rowOf(item);
		UiScreen.show(new Menu(item.submenu(), this.area.right(), row.y() - 1, this.area.x(), MIN_WIDTH));
	}

	private final class ItemList extends ListView<MenuItem> {
		private ItemList() {
			super(ROW_HEIGHT, MenuItem::label, Menu.this::pick);
		}

		private Area rowOf(MenuItem item) {
			return this.areaOf(Menu.this.items.indexOf(item));
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, MenuItem item, Area area, boolean pointed) {
			drawRow(graphics, area, pointed);
			int y = area.y() + (area.height() - Draw.TEXT_HEIGHT) / 2;

			if (item.marked()) {
				graphics.fill(area.x() + 4, area.y() + 5, area.x() + 8, area.y() + 9, Theme.accent());
			}

			Draw.text(graphics, item.label(), area.x() + PADDING + MARK_WIDTH, y, area.width() - PADDING - 2 * MARK_WIDTH, Theme.text());

			if (!item.submenu().isEmpty()) {
				Draw.rightText(graphics, Component.literal(">"), area.right() - 2, y, MARK_WIDTH, Theme.textMuted());
			}
		}
	}
}
