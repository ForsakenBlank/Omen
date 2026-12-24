package com.forsakenblank.omen.permission;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** The grants of one role or player, by permission. */
public final class Grants {
	private final Map<String, Grant> grants = new LinkedHashMap<>();

	public @Nullable Grant get(String node) {
		return this.grants.get(node);
	}

	/** Null goes back to inherit. */
	void put(String node, @Nullable Grant grant) {
		if (grant == null) {
			this.grants.remove(node);
		} else {
			this.grants.put(node, grant);
		}
	}

	/** The grant that counts for a permission: its own, then the one for its whole category, then the one for everything. */
	@Nullable Grant decide(String node) {
		Grant grant = this.grants.get(node);

		if (grant == null) {
			grant = this.grants.get(Nodes.category(node));
		}

		return grant == null ? this.grants.get(Nodes.ALL) : grant;
	}

	public Map<String, Grant> all() {
		return Collections.unmodifiableMap(this.grants);
	}

	public void clear() {
		this.grants.clear();
	}

	public void read(JsonObject json) {
		json.entrySet().forEach(entry -> this.grants.put(entry.getKey(), Grant.read(entry.getValue().getAsJsonObject())));
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		this.grants.forEach((node, grant) -> json.add(node, grant.write()));
		return json;
	}
}
