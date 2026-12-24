package com.forsakenblank.omen.command;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Shows moments in the time zone of the server. */
final class CommandTimes {
	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

	private CommandTimes() {
	}

	static String show(Instant time) {
		return FORMAT.format(time);
	}
}
