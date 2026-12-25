package com.forsakenblank.omen.feature;

import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/**
 * An ability that was on when the player left, to turn on again.
 *
 * @param ticksLeft -1 without a time limit
 * @param pass      the item it was used through, or null
 */
public record SavedAbility(int level, String options, long ticksLeft, @Nullable ItemPass pass) {
	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("level", this.level);
		json.addProperty("options", this.options);
		json.addProperty("ticksLeft", this.ticksLeft);

		if (this.pass != null) {
			json.add("pass", this.pass.write());
		}

		return json;
	}

	public static SavedAbility read(JsonObject json) {
		return new SavedAbility(json.get("level").getAsInt(), json.get("options").getAsString(), json.get("ticksLeft").getAsLong(),
			json.has("pass") ? ItemPass.read(json.getAsJsonObject("pass")) : null);
	}
}
