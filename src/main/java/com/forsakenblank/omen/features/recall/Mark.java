package com.forsakenblank.omen.features.recall;

import com.forsakenblank.omen.features.homes.Home;

import com.google.gson.JsonObject;

/**
 * The place of a Recall Mark.
 *
 * @param until the time in milliseconds when it is gone, or 0 when it stays
 */
public record Mark(Home place, long until) {
	public JsonObject write() {
		JsonObject json = this.place.write();
		json.addProperty("until", this.until);
		return json;
	}

	public static Mark read(JsonObject json) {
		return new Mark(Home.read(json), json.get("until").getAsLong());
	}
}
