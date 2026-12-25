package com.forsakenblank.omen.log;

import java.time.Instant;

import com.google.gson.JsonObject;

/**
 * One line of a player's history.
 *
 * @param target     the UUID of the player
 * @param targetName their name at that moment
 * @param by         the name of the admin
 * @param length     how long it lasts in milliseconds, and 0 when it does not end or that means nothing
 */
public record PunishmentEntry(Instant time, Kind kind, String target, String targetName, String by, long length, String reason) {
	public enum Kind {
		WARN,
		MUTE,
		KICK,
		BAN,
		/** An admin ended a mute early. */
		UNMUTE,
		/** An admin ended a ban early. */
		UNBAN
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("time", this.time.toString());
		json.addProperty("kind", this.kind.name());
		json.addProperty("target", this.target);
		json.addProperty("targetName", this.targetName);
		json.addProperty("by", this.by);
		json.addProperty("length", this.length);
		json.addProperty("reason", this.reason);
		return json;
	}

	/** Null for a line that does not make sense, for example from a newer version. */
	static PunishmentEntry read(JsonObject json) {
		try {
			return new PunishmentEntry(
				Instant.parse(AuditEntry.text(json, "time")),
				Kind.valueOf(AuditEntry.text(json, "kind")),
				AuditEntry.text(json, "target"),
				AuditEntry.text(json, "targetName"),
				AuditEntry.text(json, "by"),
				json.get("length").getAsLong(),
				AuditEntry.text(json, "reason"));
		} catch (RuntimeException e) {
			return null;
		}
	}
}
