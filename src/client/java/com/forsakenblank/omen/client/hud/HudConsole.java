package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.console.ConsoleLog;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.console.ConsoleLines;
import com.forsakenblank.omen.client.ui.console.MiniConsole;
import com.forsakenblank.omen.core.Text;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** The mini command line on the game screen. Shows new output for a while, and how to type a command. */
public final class HudConsole {
	private static final int MARGIN = 2;
	private static final int PADDING = 3;
	private static final int MIN_WIDTH = 130;
	private static final int MAX_WIDTH = 260;
	private static final long SHOWN_TIME = 12_000;

	private static List<ConsoleLines.Line> lines = List.of();
	private static int shownRevision = -1;
	private static int shownWidth;

	private HudConsole() {
	}

	/** Where it is. The screen for typing opens in the same place. */
	public static Area area(int screenWidth, int screenHeight) {
		return new Area(MARGIN, MARGIN, Mth.clamp(screenWidth / 3, MIN_WIDTH, MAX_WIDTH), Math.min(MiniConsole.wantedHeight(), screenHeight - 2 * MARGIN));
	}

	static void draw(GuiGraphics graphics) {
		int width = area(graphics.guiWidth(), graphics.guiHeight()).width() - 2 * PADDING;

		if (shownRevision != ConsoleLog.revision() || shownWidth != width) {
			shownRevision = ConsoleLog.revision();
			shownWidth = width;
			lines = ConsoleLines.cut(width);
		}

		long oldest = Util.getMillis() - SHOWN_TIME;
		List<ConsoleLines.Line> last = lines.subList(Math.max(0, lines.size() - ClientData.consoleLines), lines.size());
		List<ConsoleLines.Line> shown = last.stream().filter(line -> line.time() > oldest).toList();
		int y = MARGIN + PADDING;
		graphics.fill(MARGIN, MARGIN, MARGIN + width + 2 * PADDING, y + (shown.size() + 1) * Draw.LINE_HEIGHT + 1, Theme.hud());

		for (ConsoleLines.Line line : shown) {
			graphics.drawString(Draw.font(), line.text(), MARGIN + PADDING + line.indent(), y, Theme.text());
			y += Draw.LINE_HEIGHT;
		}

		Draw.text(graphics, Text.tr("ui.hud.type", "Press %s to type a command", OmenKeys.commandLine().getTranslatedKeyMessage()),
			MARGIN + PADDING, y, width, Theme.textMuted());
	}
}
