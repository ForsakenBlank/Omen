package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.console.ConsoleLog;
import com.forsakenblank.omen.client.ui.Draw;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Everything in the console, cut in lines that fit. */
public final class ConsoleLines {
	private static final int INDENT = 6;

	private ConsoleLines() {
	}

	/** @param time when it was added */
	public record Line(FormattedCharSequence text, int indent, long time) {
	}

	public static List<Line> cut(int width) {
		List<Line> lines = new ArrayList<>();

		for (ConsoleLog.Entry entry : ConsoleLog.entries()) {
			boolean command = entry.kind() == ConsoleLog.Kind.COMMAND;
			Component text = command
				? Component.empty().append(Text.plain("> ").withColor(Theme.accent())).append(entry.text().copy().withColor(Theme.textMuted()))
				: entry.text();
			int indent = command ? 0 : INDENT;

			for (FormattedCharSequence line : Draw.font().split(text, Math.max(1, width - indent))) {
				lines.add(new Line(line, indent, entry.time()));
			}
		}

		return lines;
	}
}
