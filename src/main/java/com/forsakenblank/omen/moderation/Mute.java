package com.forsakenblank.omen.moderation;

import com.google.gson.JsonObject;

/**
 * Why someone cannot chat.
 *
 * @param until in milliseconds, or 0 when it does not end by itself
 */
public record Mute(String by, String reason, long until) {
	public boolean isOver() {
		return this.until != 0 && System.currentTimeMillis() >= this.until;
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("by", this.by);
		json.addProperty("reason", this.reason);
		json.addProperty("until", this.until);
		return json;
	}

	public static Mute read(JsonObject json) {
		return new Mute(json.get("by").getAsString(), json.get("reason").getAsString(), json.get("until").getAsLong());
	}
}
