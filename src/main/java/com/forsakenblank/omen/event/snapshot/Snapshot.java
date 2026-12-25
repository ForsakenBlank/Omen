package com.forsakenblank.omen.event.snapshot;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** What is known about one snapshot without its file, where the things of the players are. */
public final class Snapshot {
	private final String id;
	private final String name;
	private final long time;
	private final String by;
	/** Everyone in it, with their names. */
	final Map<UUID, String> players = new LinkedHashMap<>();
	/** Who got their things back. Their own files know it too, and those count. */
	final Set<UUID> given = new HashSet<>();
	/** Who gets their things back as soon as they are here. */
	final Set<UUID> due = new HashSet<>();

	Snapshot(String id, String name, long time, String by) {
		this.id = id;
		this.name = name;
		this.time = time;
		this.by = by;
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	/** In milliseconds. */
	public long time() {
		return this.time;
	}

	public String by() {
		return this.by;
	}

	public Map<UUID, String> players() {
		return Collections.unmodifiableMap(this.players);
	}

	public Set<UUID> given() {
		return Collections.unmodifiableSet(this.given);
	}

	public Set<UUID> due() {
		return Collections.unmodifiableSet(this.due);
	}

	/** If there is still something in it for someone. */
	public boolean isOpen() {
		return this.given.size() < this.players.size();
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("name", this.name);
		json.addProperty("time", this.time);
		json.addProperty("by", this.by);
		JsonObject playerJson = new JsonObject();
		this.players.forEach((player, known) -> playerJson.addProperty(player.toString(), known));
		json.add("players", playerJson);
		json.add("given", write(this.given));
		json.add("due", write(this.due));
		return json;
	}

	private static JsonArray write(Set<UUID> ids) {
		JsonArray list = new JsonArray();
		ids.forEach(id -> list.add(id.toString()));
		return list;
	}

	static Snapshot read(JsonObject json) {
		Snapshot snapshot = new Snapshot(json.get("id").getAsString(), json.get("name").getAsString(), json.get("time").getAsLong(), json.get("by").getAsString());
		json.getAsJsonObject("players").entrySet().forEach(entry -> snapshot.players.put(UUID.fromString(entry.getKey()), entry.getValue().getAsString()));
		json.getAsJsonArray("given").forEach(id -> snapshot.given.add(UUID.fromString(id.getAsString())));
		json.getAsJsonArray("due").forEach(id -> snapshot.due.add(UUID.fromString(id.getAsString())));
		return snapshot;
	}
}
