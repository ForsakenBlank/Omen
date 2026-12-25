package com.forsakenblank.omen.client.hud;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.console.ConsoleLog;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.HudPart;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.console.ConsoleLines;
import com.forsakenblank.omen.client.ui.console.MiniConsole;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.stream.IntStream;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** The mini command line on the game screen. Shows new output for a while, and how to type a command. */
public final class HudConsole implements HudPanel {
	private static final int MARGIN = 2;
	private static final int PADDING = 3;
	private static final int MIN_WIDTH = 130;
	private static final int MAX_WIDTH = 260;
	private static final long SHOWN_TIME = 12_000;

	private static List<ConsoleLines.Line> all = List.of();
	private static int shownRevision = -1;
	private static int shownWidth;

	private final int width;
	private final List<ConsoleLines.Line> lines;

	private HudConsole(int width, List<ConsoleLines.Line> lines) {
		this.width = width;
		this.lines = lines;
	}

	private static int widthOn(int screenWidth) {
		return Mth.clamp(screenWidth / 3, MIN_WIDTH, MAX_WIDTH);
	}

	/** Where the screen for typing opens: the same place, in its normal size. */
	public static Area typingArea(int screenWidth, int screenHeight) {
		int height = Math.min(MiniConsole.wantedHeight(), screenHeight - 2 * MARGIN);
		return ClientData.hud(HudPart.CONSOLE).placeUnscaled(widthOn(screenWidth), height, screenWidth, screenHeight);
	}

	static HudPanel now(int screenWidth) {
		int width = widthOn(screenWidth);
		int inner = width - 2 * PADDING;

		if (shownRevision != ConsoleLog.revision() || shownWidth != inner) {
			shownRevision = ConsoleLog.revision();
			shownWidth = inner;
			all = ConsoleLines.cut(inner);
		}

		long oldest = Util.getMillis() - SHOWN_TIME;
		List<ConsoleLines.Line> last = all.subList(Math.max(0, all.size() - ClientData.consoleLines), all.size());
		return new HudConsole(width, last.stream().filter(line -> line.time() > oldest).toList());
	}

	/** As large as it can get, for moving it around. */
	static HudPanel sample(int screenWidth) {
		return new HudConsole(widthOn(screenWidth), IntStream.rangeClosed(1, ClientData.consoleLines)
			.mapToObj(line -> new ConsoleLines.Line(Text.tr("ui.hud.sample_line", "Line %s", line).getVisualOrderText(), 0, 0)).toList());
	}

	@Override
	public int width() {
		return this.width;
	}

	@Override
	public int height() {
		return PADDING + (this.lines.size() + 1) * Draw.LINE_HEIGHT + 1;
	}

	@Override
	public void draw(GuiGraphics graphics) {
		graphics.fill(0, 0, this.width, this.height(), Theme.hud());
		int y = PADDING;

		for (ConsoleLines.Line line : this.lines) {
			graphics.drawString(Draw.font(), line.text(), PADDING + line.indent(), y, Theme.text());
			y += Draw.LINE_HEIGHT;
		}

		Draw.text(graphics, Text.tr("ui.hud.type", "Press %s to type a command", OmenKeys.commandLine().getTranslatedKeyMessage()),
			PADDING, y, this.width - 2 * PADDING, Theme.textMuted());
	}
}
