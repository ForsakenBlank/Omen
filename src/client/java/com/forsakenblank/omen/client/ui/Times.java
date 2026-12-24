package com.forsakenblank.omen.client.ui;

import java.util.concurrent.TimeUnit;

/** Writes how long something still takes. */
public final class Times {
	private Times() {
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
