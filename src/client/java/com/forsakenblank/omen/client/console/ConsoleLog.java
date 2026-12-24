package com.forsakenblank.omen.client.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** What the console shows. Kept until the player leaves the world. */
public final class ConsoleLog {
	private static final int MAX_ENTRIES = 500;
	private static final List<Entry> ENTRIES = new ArrayList<>();
	private static int revision;

	private ConsoleLog() {
	}

	public enum Kind {
		/** What the player typed. */
		COMMAND,
		OUTPUT,
		PROBLEM
	}

	/** @param time when it was added, on the clock of {@link Util#getMillis} */
	public record Entry(Kind kind, Component text, long time) {
	}

	static void add(Kind kind, Component text) {
		ENTRIES.add(new Entry(kind, text, Util.getMillis()));

		if (ENTRIES.size() > MAX_ENTRIES) {
			ENTRIES.removeFirst();
		}

		revision++;
	}

	public static void clear() {
		ENTRIES.clear();
		revision++;
	}

	/** Oldest first. */
	public static List<Entry> entries() {
		return Collections.unmodifiableList(ENTRIES);
	}

	/** Another number after every change. */
	public static int revision() {
		return revision;
	}
}
