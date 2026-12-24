package com.forsakenblank.omen.setting;

/** An enum that can be picked in a setting. */
public interface Choice {
	/** What is typed and saved. */
	String id();

	/** What is shown. */
	String label();
}
