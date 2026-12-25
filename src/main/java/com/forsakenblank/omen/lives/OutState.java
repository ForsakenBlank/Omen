package com.forsakenblank.omen.lives;

import com.google.gson.JsonObject;

/**
 * What was done to someone who is out of lives, so that it can be undone.
 *
 * @param until when a ban ends, in milliseconds, and 0 for other rules
 * @param mode  the name of the game mode they had before
 */
public record OutState(OutRule rule, long until, String mode) {
	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("rule", this.rule.id());
		json.addProperty("until", this.until);
		json.addProperty("mode", this.mode);
		return json;
	}

	public static OutState read(JsonObject json) {
		String id = json.get("rule").getAsString();

		for (OutRule rule : OutRule.values()) {
			if (rule.id().equals(id)) {
				return new OutState(rule, json.get("until").getAsLong(), json.get("mode").getAsString());
			}
		}

		throw new IllegalStateException("Unknown out of lives rule " + id);
	}
}
