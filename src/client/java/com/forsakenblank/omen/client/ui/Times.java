package com.forsakenblank.omen.client.ui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/** Writes moments, and how long something still takes. */
public final class Times {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

	private Times() {
	}

	/** A moment in the time zone of this computer. */
	public static String date(long milliseconds) {
		return DATE.format(Instant.ofEpochMilli(milliseconds));
	}

	/** At most three letters, such as 45s or 12m. Rounded up, so it never says 0. */
	public static String brief(long milliseconds) {
		long seconds = Math.ceilDiv(milliseconds, 1000);

		if (seconds < 100) {
			return seconds + "s";
		}

		if (seconds < TimeUnit.MINUTES.toSeconds(100)) {
			return Math.ceilDiv(seconds, 60) + "m";
		}

		if (seconds < TimeUnit.HOURS.toSeconds(100)) {
			return Math.ceilDiv(seconds, 3600) + "h";
		}

		return Math.ceilDiv(seconds, 86400) + "d";
	}
}
