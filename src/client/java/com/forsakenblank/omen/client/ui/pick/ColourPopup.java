package com.forsakenblank.omen.client.ui.pick;

import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.layer.Popup;
import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.ListView;
import com.forsakenblank.omen.client.ui.widget.UiButton;
import com.forsakenblank.omen.core.Text;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/** Picks one of the sixteen colours of Minecraft. Any other colour can be typed. */
public final class ColourPopup extends Popup {
	private static final int COLUMNS = 4;
	private static final int CELL = 22;
	private static final int WIDTH = 150;
	private static final List<ChatFormatting> COLOURS = Arrays.stream(ChatFormatting.values()).filter(ChatFormatting::isColor).toList();

	private final ColourList list;

	public ColourPopup(IntConsumer onPick) {
		super(Text.tr("ui.colour.title", "Pick a colour"), WIDTH);
		this.list = this.add(new ColourList(colour -> {
			this.close();
			onPick.accept(rgb(colour));
		}));
		this.list.setEntries(COLOURS);
		this.button(new UiButton(Text.tr("ui.cancel", "Cancel"), this::close));
	}

	private static int rgb(ChatFormatting colour) {
		return Objects.requireNonNull(colour.getColor());
	}

	@Override
	protected int contentHeight(int width) {
		return this.list.heightFor(COLOURS.size());
	}

	@Override
	protected void arrangeContent(Area area) {
		Group.put(this.list, area);
	}

	private static final class ColourList extends ListView<ChatFormatting> {
		private ColourList(Consumer<ChatFormatting> onPick) {
			super(CELL, colour -> Text.plain(colour.getName()), onPick);
		}

		@Override
		protected int columns() {
			return COLUMNS;
		}

		@Override
		protected Component hint(ChatFormatting colour) {
			return Text.plain(colour.getName().replace('_', ' '));
		}

		@Override
		protected void drawEntry(GuiGraphics graphics, ChatFormatting colour, Area area, boolean pointed) {
			Draw.box(graphics, area.inset(2), ARGB.opaque(rgb(colour)), pointed ? Theme.text() : Theme.line());
		}
	}
}
