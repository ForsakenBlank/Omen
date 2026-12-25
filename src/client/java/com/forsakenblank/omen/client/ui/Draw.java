package com.forsakenblank.omen.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Drawing that several widgets share. */
public final class Draw {
	/** The height of capital letters, for putting text in the middle of something. */
	public static final int TEXT_HEIGHT = 8;
	public static final int LINE_HEIGHT = 10;
	public static final int ICON_SIZE = 16;
	/** The mark of a favourite. */
	public static final String STAR = "\u2605";
	/** A mouse position that is over nothing, for things that are covered. */
	public static final int NO_MOUSE = -100_000;

	private Draw() {
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	/** If a widget has to show that the keyboard is on it. After a click that would only be in the way. */
	public static boolean showsFocus(AbstractWidget widget) {
		return widget.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
	}

	public static void box(GuiGraphics graphics, Area area, int fill, int border) {
		graphics.fill(area.x(), area.y(), area.right(), area.bottom(), fill);
		graphics.renderOutline(area.x(), area.y(), area.width(), area.height(), border);
	}

	/** Shortened with dots when it does not fit. */
	public static FormattedCharSequence fit(Component text, int width) {
		return font().width(text) <= width ? text.getVisualOrderText() : StringWidget.clipText(text, font(), Math.max(0, width));
	}

	public static void text(GuiGraphics graphics, Component text, int x, int y, int width, int colour) {
		graphics.drawString(font(), fit(text, width), x, y, colour);
	}

	public static void centredText(GuiGraphics graphics, Component text, int centreX, int y, int width, int colour) {
		graphics.drawCenteredString(font(), fit(text, width), centreX, y, colour);
	}

	public static void rightText(GuiGraphics graphics, Component text, int right, int y, int width, int colour) {
		FormattedCharSequence shown = fit(text, width);
		graphics.drawString(font(), shown, right - font().width(shown), y, colour);
	}

	/** An item as a picture, without a count or durability. */
	public static void icon(GuiGraphics graphics, Item item, int x, int y) {
		graphics.renderFakeItem(new ItemStack(item), x, y);
	}
}
