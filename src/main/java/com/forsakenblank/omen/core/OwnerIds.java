package com.forsakenblank.omen.core;

import com.forsakenblank.omen.Omen;

import java.util.UUID;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/** The owner of the server. The singleplayer host and the server console are owner as well, see {@code PermissionService}. */
public final class OwnerIds {
	/** The owner's Minecraft account UUID, with or without dashes. */
	private static final String OWNER_UUID = "a5b8a1fc-381e-443c-9646-72b7528471b6";

	private static final Pattern PLAIN = Pattern.compile("([0-9a-fA-F]{8})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{12})");
	private static final @Nullable UUID OWNER = parse(OWNER_UUID);

	private OwnerIds() {
	}

	public static boolean isOwner(UUID player) {
		return player.equals(OWNER);
	}

	/** Warns in the log when nobody is set as owner. */
	public static void check() {
		if (OWNER == null) {
			Omen.LOGGER.warn("============================================================");
			Omen.LOGGER.warn("No valid owner UUID is set in core/OwnerIds.java.");
			Omen.LOGGER.warn("Only the singleplayer host and the server console are owner.");
			Omen.LOGGER.warn("============================================================");
		}
	}

	private static @Nullable UUID parse(String text) {
		String plain = text.replace("-", "").trim();

		if (!PLAIN.matcher(plain).matches()) {
			return null;
		}

		return UUID.fromString(PLAIN.matcher(plain).replaceFirst("$1-$2-$3-$4-$5"));
	}
}
