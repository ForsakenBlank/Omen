package com.forsakenblank.omen.feature;

import com.google.gson.JsonObject;

/** An ability that was on when the player left, to turn on again. {@code ticksLeft} is -1 without a time limit. */
public record SavedAbility(int level, String options, long ticksLeft) {
	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("level", this.level);
		json.addProperty("options", this.options);
		json.addProperty("ticksLeft", this.ticksLeft);
		return json;
	}

	public static SavedAbility read(JsonObject json) {
		return new SavedAbility(json.get("level").getAsInt(), json.get("options").getAsString(), json.get("ticksLeft").getAsLong());
	}
}
