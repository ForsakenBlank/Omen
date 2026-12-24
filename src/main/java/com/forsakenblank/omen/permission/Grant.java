package com.forsakenblank.omen.permission;

import com.google.gson.JsonObject;

/**
 * What a role or player is told about one permission. Having no grant means it is inherited.
 *
 * @param levels which levels are allowed. Only matters for features.
 * @param edit   if they can change the feature's settings for themselves. Only matters for features.
 */
public record Grant(boolean allow, int levels, boolean edit) {
	public static final Grant EVERYTHING = new Grant(true, Levels.ALL, true);
	public static final Grant DENY = new Grant(false, Levels.NONE, false);

	public static Grant allow(int levels, boolean edit) {
		return new Grant(true, levels, edit);
	}

	/** How a grant is shown and logged. Null is no grant. */
	public static String describe(Grant grant, boolean forFeature) {
		if (grant == null) {
			return "inherit";
		}

		if (!grant.allow) {
			return "deny";
		}

		return forFeature
			? "allow, levels: " + Levels.format(grant.levels) + ", " + (grant.edit ? "use and edit" : "use only")
			: "allow";
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("state", this.allow ? "allow" : "deny");

		if (this.allow) {
			json.add("levels", Levels.write(this.levels));
			json.addProperty("edit", this.edit);
		}

		return json;
	}

	static Grant read(JsonObject json) {
		return switch (json.get("state").getAsString()) {
			case "allow" -> allow(Levels.read(json.get("levels")), json.get("edit").getAsBoolean());
			case "deny" -> DENY;
			default -> throw new IllegalArgumentException("Unknown state " + json.get("state"));
		};
	}
}
