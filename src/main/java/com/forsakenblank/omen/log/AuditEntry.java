package com.forsakenblank.omen.log;

import java.time.Instant;
import java.time.format.DateTimeParseException;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** One line of the audit log. {@code before} and {@code after} are empty when they do not apply. */
public record AuditEntry(Instant time, String actorId, String actorName, String action, String target, String before, String after) {
	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("time", this.time.toString());
		json.addProperty("actor", this.actorId);
		json.addProperty("actorName", this.actorName);
		json.addProperty("action", this.action);
		json.addProperty("target", this.target);
		json.addProperty("before", this.before);
		json.addProperty("after", this.after);
		return json;
	}

	static AuditEntry read(JsonObject json) {
		return new AuditEntry(
			time(text(json, "time")),
			text(json, "actor"),
			text(json, "actorName"),
			text(json, "action"),
			text(json, "target"),
			text(json, "before"),
			text(json, "after"));
	}

	private static Instant time(String text) {
		try {
			return Instant.parse(text);
		} catch (DateTimeParseException e) {
			return Instant.EPOCH;
		}
	}

	static String text(JsonObject json, String key) {
		JsonElement element = json.get(key);
		return element == null || !element.isJsonPrimitive() ? "" : element.getAsString();
	}
}
