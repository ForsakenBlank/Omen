package com.forsakenblank.omen.log;

import java.time.Instant;
import java.time.format.DateTimeParseException;

import com.google.gson.JsonObject;

/**
 * One change of the lives or max hearts of a player.
 *
 * @param hearts  true when it is about max hearts, with the amount in half hearts
 * @param kind    what happened
 * @param amount  what was added, below 0 for what was taken. For a gift it is what the receiver got
 * @param target  who it happened to
 * @param cause   who caused it, or nobody when it is empty
 * @param undoes  the ID of the entry this one takes back, or empty
 */
public record LifeEntry(String id, Instant time, boolean hearts, Kind kind, int amount, Person target, Person cause, String undoes) {
	public enum Kind {
		DEATH,
		GIFT,
		GIVE,
		TAKE,
		SET,
		RESET,
		/** A ban ended and they got lives again. */
		BAN_OVER,
		/** Max hearts changed. */
		CHANGE,
		UNDO
	}

	/**
	 * Someone in the log, with how they looked at that moment.
	 *
	 * @param uuid  empty for mobs and nobody
	 * @param name  their real name
	 * @param shown what others saw them as
	 * @param look  what was different about them, such as a cloak, or empty
	 */
	public record Person(String uuid, String name, String shown, String look) {
		public static final Person NOBODY = new Person("", "", "", "");

		public static Person plain(String uuid, String name) {
			return new Person(uuid, name, name, "");
		}

		public boolean isNobody() {
			return this.name.isEmpty();
		}

		/** If others did not see who it really was. */
		public boolean hidden() {
			return !this.name.equals(this.shown);
		}

		private void write(JsonObject json, String key) {
			json.addProperty(key, this.uuid);
			json.addProperty(key + "Name", this.name);
			json.addProperty(key + "Shown", this.shown);
			json.addProperty(key + "Look", this.look);
		}

		private static Person read(JsonObject json, String key) {
			return new Person(AuditEntry.text(json, key), AuditEntry.text(json, key + "Name"), AuditEntry.text(json, key + "Shown"), AuditEntry.text(json, key + "Look"));
		}
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("time", this.time.toString());
		json.addProperty("hearts", this.hearts);
		json.addProperty("kind", this.kind.name());
		json.addProperty("amount", this.amount);
		this.target.write(json, "target");
		this.cause.write(json, "cause");
		json.addProperty("undoes", this.undoes);
		return json;
	}

	/** Null for a line that does not make sense, for example from a newer version. */
	static LifeEntry read(JsonObject json) {
		try {
			return new LifeEntry(
				AuditEntry.text(json, "id"),
				time(AuditEntry.text(json, "time")),
				json.get("hearts").getAsBoolean(),
				Kind.valueOf(AuditEntry.text(json, "kind")),
				json.get("amount").getAsInt(),
				Person.read(json, "target"),
				Person.read(json, "cause"),
				AuditEntry.text(json, "undoes"));
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Instant time(String text) {
		try {
			return Instant.parse(text);
		} catch (DateTimeParseException e) {
			return Instant.EPOCH;
		}
	}
}
