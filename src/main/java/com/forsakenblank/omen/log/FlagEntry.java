package com.forsakenblank.omen.log;

import java.time.Instant;

import com.google.gson.JsonObject;

/**
 * Something about a player that looked like cheating.
 *
 * @param value what they did, such as how far they reached
 * @param most  what is normal for them at most
 * @param times how often it happened since the entry before
 * @param place where they were, in words
 */
public record FlagEntry(Instant time, Kind kind, LifeEntry.Person who, double value, double most, int times, String place) {
	public enum Kind {
		/** In blocks. */
		REACH,
		/** In blocks per second. */
		SPEED,
		/** In blocks above the last place where they stood. */
		FLIGHT,
		/** In hits per second. */
		ATTACKS
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("time", this.time.toString());
		json.addProperty("kind", this.kind.name());
		json.addProperty("who", this.who.uuid());
		json.addProperty("name", this.who.name());
		json.addProperty("shown", this.who.shown());
		json.addProperty("value", this.value);
		json.addProperty("most", this.most);
		json.addProperty("times", this.times);
		json.addProperty("place", this.place);
		return json;
	}

	/** Null for a line that does not make sense, for example from a newer version. */
	static FlagEntry read(JsonObject json) {
		try {
			return new FlagEntry(
				Instant.parse(AuditEntry.text(json, "time")),
				Kind.valueOf(AuditEntry.text(json, "kind")),
				new LifeEntry.Person(AuditEntry.text(json, "who"), AuditEntry.text(json, "name"), AuditEntry.text(json, "shown"), ""),
				json.get("value").getAsDouble(),
				json.get("most").getAsDouble(),
				json.get("times").getAsInt(),
				AuditEntry.text(json, "place"));
		} catch (RuntimeException e) {
			return null;
		}
	}
}
