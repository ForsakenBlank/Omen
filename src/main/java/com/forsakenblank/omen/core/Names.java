package com.forsakenblank.omen.core;

import java.util.Locale;

import net.minecraft.util.StringUtil;

/** Names that people make up, such as those of roles and presets, and the IDs made from them. */
public final class Names {
	public static final int MAX_LENGTH = 32;

	private Names() {
	}

	/** Gives the name without spaces around it. */
	public static String check(String name) throws RefusedException {
		String clean = name.trim();

		if (clean.isEmpty() || clean.length() > MAX_LENGTH || !clean.equals(StringUtil.filterText(clean))) {
			throw new RefusedException(Text.tr("name.length", "A name must be 1 to %s normal characters.", MAX_LENGTH));
		}

		return clean;
	}

	/** What it is called in commands and files, such as {@code normal_smp}. */
	public static String id(String name) throws RefusedException {
		String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");

		if (id.isEmpty()) {
			throw new RefusedException(Text.tr("name.no_id", "A name needs at least one letter from a to z or a number."));
		}

		return id;
	}
}
