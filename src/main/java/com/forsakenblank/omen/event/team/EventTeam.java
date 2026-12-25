package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** One team. Has nothing to do with the teams of Minecraft, which stay as they are. Only {@link Teams} changes it. */
public final class EventTeam {
	private static final ChoiceType<LifeColour> COLOURS = new ChoiceType<>(LifeColour.class);

	private final String id;
	/** For the file of the team chest, so that a new team with an old name never gets an old chest. */
	private final UUID chest;
	String name;
	LifeColour colour;
	boolean friendlyFire = true;
	/** With the last known names. Nobody is in two teams. */
	final Map<UUID, String> members = new LinkedHashMap<>();

	EventTeam(String id, UUID chest, String name, LifeColour colour) {
		this.id = id;
		this.chest = chest;
		this.name = name;
		this.colour = colour;
	}

	public String id() {
		return this.id;
	}

	public UUID chest() {
		return this.chest;
	}

	public String name() {
		return this.name;
	}

	public LifeColour colour() {
		return this.colour;
	}

	/** If members can hurt each other. */
	public boolean friendlyFire() {
		return this.friendlyFire;
	}

	public Map<UUID, String> members() {
		return Collections.unmodifiableMap(this.members);
	}

	public MutableComponent displayName() {
		return Component.literal(this.name).withStyle(this.colour.formatting());
	}

	/** What goes before the names of its members. */
	public MutableComponent tag() {
		return Component.literal("[" + this.name + "] ").withStyle(this.colour.formatting());
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("chest", this.chest.toString());
		json.addProperty("name", this.name);
		json.addProperty("colour", this.colour.id());
		json.addProperty("friendlyFire", this.friendlyFire);
		JsonObject memberJson = new JsonObject();
		this.members.forEach((member, known) -> memberJson.addProperty(member.toString(), known));
		json.add("members", memberJson);
		return json;
	}

	static EventTeam read(JsonObject json) throws RefusedException {
		EventTeam team = new EventTeam(json.get("id").getAsString(), UUID.fromString(json.get("chest").getAsString()), json.get("name").getAsString(),
			COLOURS.parse(json.get("colour").getAsString()));
		team.friendlyFire = json.get("friendlyFire").getAsBoolean();
		json.getAsJsonObject("members").entrySet().forEach(entry -> team.members.put(UUID.fromString(entry.getKey()), entry.getValue().getAsString()));
		return team;
	}
}
