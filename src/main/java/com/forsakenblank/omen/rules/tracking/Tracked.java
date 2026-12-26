package com.forsakenblank.omen.rules.tracking;

import java.util.UUID;

/** One mace or super weapon that exists, with where it was last seen. */
public final class Tracked {
	private final UUID id;
	/** Which one it is, when a tracker counts different things. For a super weapon the key of its entry, and empty for a mace. */
	private final String what;
	TrackedPlace place;
	/** In milliseconds. */
	long seen;
	/** How many times in a row it was not where it should be, although that place could be searched. */
	int missed;

	Tracked(UUID id, String what, TrackedPlace place, long seen) {
		this.id = id;
		this.what = what;
		this.place = place;
		this.seen = seen;
	}

	public UUID id() {
		return this.id;
	}

	public String what() {
		return this.what;
	}

	/** Short enough to type. */
	public String shortId() {
		return this.id.toString().substring(0, 8);
	}

	public TrackedPlace place() {
		return this.place;
	}

	public long seen() {
		return this.seen;
	}
}
