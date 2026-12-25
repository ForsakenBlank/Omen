package com.forsakenblank.omen.setting;

import java.time.LocalDateTime;

import org.jspecify.annotations.Nullable;

/**
 * A date and time on the clock of the server, or none.
 *
 * @param fromNow only filled in between typing and reaching the server, whose clock decides: how many milliseconds from now
 */
public record Moment(@Nullable LocalDateTime time, long fromNow) {
	public static final Moment NONE = new Moment(null, 0);

	public static Moment at(LocalDateTime time) {
		return new Moment(time, 0);
	}
}
