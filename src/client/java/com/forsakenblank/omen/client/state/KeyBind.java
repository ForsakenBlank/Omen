package com.forsakenblank.omen.client.state;

import com.google.gson.JsonObject;

/** Something that happens when the player presses a key during the game. After changing one, call {@link ClientData#changed}. */
public final class KeyBind {
	public KeyCombo keys;
	public PinTarget target;

	public KeyBind(KeyCombo keys, PinTarget target) {
		this.keys = keys;
		this.target = target;
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		this.keys.write(json);
		json.add("target", this.target.write());
		return json;
	}

	static KeyBind read(JsonObject json) {
		return new KeyBind(KeyCombo.read(json), PinTarget.read(json.getAsJsonObject("target")));
	}
}
