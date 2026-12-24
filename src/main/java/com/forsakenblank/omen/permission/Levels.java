package com.forsakenblank.omen.permission;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A set of levels, kept as the bits of a number. Bit 0 is level 1. */
public final class Levels {
	/** Every level, including ones a feature gets later. */
	public static final int ALL = -1;
	public static final int NONE = 0;
	public static final int MAX = 30;

	private Levels() {
	}

	public static int only(int level) {
		return 1 << (level - 1);
	}

	/** The levels 1 up to and including this one. */
	public static int upTo(int level) {
		return (1 << level) - 1;
	}

	public static boolean has(int levels, int level) {
		return (levels & only(level)) != 0;
	}

	public static List<Integer> list(int levels) {
		List<Integer> list = new ArrayList<>();

		for (int level = 1; level <= MAX; level++) {
			if (has(levels, level)) {
				list.add(level);
			}
		}

		return list;
	}

	public static int highest(int levels) {
		return Integer.SIZE - Integer.numberOfLeadingZeros(levels & upTo(MAX));
	}

	public static String format(int levels) {
		return levels == ALL ? "all" : list(levels).stream().map(String::valueOf).collect(Collectors.joining(", "));
	}

	static JsonElement write(int levels) {
		if (levels == ALL) {
			return new JsonPrimitive("all");
		}

		JsonArray array = new JsonArray();
		list(levels).forEach(array::add);
		return array;
	}

	static int read(JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsString().equals("all")) {
			return ALL;
		}

		int levels = NONE;

		for (JsonElement element : json.getAsJsonArray()) {
			int level = element.getAsInt();

			if (level < 1 || level > MAX) {
				throw new IllegalArgumentException("There is no level " + level);
			}

			levels |= only(level);
		}

		return levels;
	}
}
