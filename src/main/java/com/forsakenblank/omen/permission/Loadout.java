package com.forsakenblank.omen.permission;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** A set of abilities and traits, with the levels of each. Only {@link LoadoutStore} changes them. */
public final class Loadout {
	private final String id;
	String name;
	/** By feature ID. */
	final Map<String, Grant> features = new LinkedHashMap<>();

	Loadout(String id, String name) {
		this.id = id;
		this.name = name;
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public Map<String, Grant> features() {
		return Collections.unmodifiableMap(this.features);
	}
}
