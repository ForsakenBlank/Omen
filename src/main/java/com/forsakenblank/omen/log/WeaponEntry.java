package com.forsakenblank.omen.log;

import java.time.Instant;

import com.google.gson.JsonObject;

/**
 * Someone used a super weapon.
 *
 * @param weapon   the ID of the weapon
 * @param name     what it was called then
 * @param place    what was aimed at, in words
 * @param distance how far away that was, in blocks
 */
public record WeaponEntry(Instant time, LifeEntry.Person who, String weapon, String name, String place, int distance) {
	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("time", this.time.toString());
		json.addProperty("who", this.who.uuid());
		json.addProperty("name", this.who.name());
		json.addProperty("shown", this.who.shown());
		json.addProperty("weapon", this.weapon);
		json.addProperty("weaponName", this.name);
		json.addProperty("place", this.place);
		json.addProperty("distance", this.distance);
		return json;
	}

	/** Null for a line that does not make sense, for example from a newer version. */
	static WeaponEntry read(JsonObject json) {
		try {
			return new WeaponEntry(
				Instant.parse(AuditEntry.text(json, "time")),
				new LifeEntry.Person(AuditEntry.text(json, "who"), AuditEntry.text(json, "name"), AuditEntry.text(json, "shown"), ""),
				AuditEntry.text(json, "weapon"),
				AuditEntry.text(json, "weaponName"),
				AuditEntry.text(json, "place"),
				json.get("distance").getAsInt());
		} catch (RuntimeException e) {
			return null;
		}
	}
}
