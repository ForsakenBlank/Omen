package com.forsakenblank.omen.feature;

import com.google.gson.JsonObject;

/** When a player last used a feature and how many charges they have used. Times are in real time, so they run on while offline. */
public final class LimitState {
	long lastUsed;
	int chargesUsed;
	/** The moment from which the next charge is refilling. */
	long refillFrom;

	/** Gives back the charges that have refilled by now. */
	void refill(long now, long refillTime) {
		// The clock of the computer can be set back.
		this.lastUsed = Math.min(this.lastUsed, now);
		this.refillFrom = Math.min(this.refillFrom, now);

		if (this.chargesUsed > 0) {
			long refilled = (now - this.refillFrom) / refillTime;
			this.chargesUsed = (int) Math.max(0, this.chargesUsed - refilled);
			this.refillFrom += refilled * refillTime;
		}
	}

	/** How long someone still has to wait, in milliseconds. */
	public long cooldownLeft(long now, long cooldown) {
		return Math.max(0, Math.min(this.lastUsed, now) + cooldown - now);
	}

	public void use(long now) {
		if (this.chargesUsed == 0) {
			this.refillFrom = now;
		}

		this.chargesUsed++;
		this.lastUsed = now;
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("lastUsed", this.lastUsed);
		json.addProperty("chargesUsed", this.chargesUsed);
		json.addProperty("refillFrom", this.refillFrom);
		return json;
	}

	public static LimitState read(JsonObject json) {
		LimitState state = new LimitState();
		state.lastUsed = json.get("lastUsed").getAsLong();
		state.chargesUsed = Math.max(0, json.get("chargesUsed").getAsInt());
		state.refillFrom = json.get("refillFrom").getAsLong();
		return state;
	}
}
