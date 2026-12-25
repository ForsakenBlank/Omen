package com.forsakenblank.omen.rules.maces;

import java.util.UUID;

/** One mace that exists, with where it was last seen. */
public final class Mace {
	private final UUID id;
	MacePlace place;
	/** In milliseconds. */
	long seen;
	/** How many times in a row it was not where it should be, although that place could be searched. */
	int missed;

	Mace(UUID id, MacePlace place, long seen) {
		this.id = id;
		this.place = place;
		this.seen = seen;
	}

	public UUID id() {
		return this.id;
	}

	/** Short enough to type. */
	public String shortId() {
		return this.id.toString().substring(0, 8);
	}

	public MacePlace place() {
		return this.place;
	}

	public long seen() {
		return this.seen;
	}
}
