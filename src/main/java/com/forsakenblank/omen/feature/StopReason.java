package com.forsakenblank.omen.feature;

/** Why an ability ended. */
public enum StopReason {
	/** The player turned it off. */
	TURNED_OFF(true),
	TIME_LIMIT(true),
	/** Something in the feature's own rules ended it, such as getting hit. */
	BROKEN(true),
	/** It did what it was turned on for. */
	USED_UP(true),
	/** Another level or option takes its place right away. */
	REPLACED(false),
	/** The player got a new body, for example when leaving the End. It starts again right away. */
	RESPAWNED(false),
	DEATH(false),
	LOGOUT(true),
	SERVER_STOP(false),
	PANIC(false),
	LOCKDOWN(false),
	/** Another player silenced them. */
	SILENCED(true),
	/** An admin froze the player. */
	FROZEN(false),
	PERMISSION_LOST(false),
	/** The player went into an arena where it does not work. */
	ARENA(false),
	/** The feature had a bug. */
	ERROR(false);

	private final boolean endDebuffs;

	StopReason(boolean endDebuffs) {
		this.endDebuffs = endDebuffs;
	}

	/** If debuffs that happen when an ability ends count for this reason. */
	public boolean endDebuffs() {
		return this.endDebuffs;
	}
}
