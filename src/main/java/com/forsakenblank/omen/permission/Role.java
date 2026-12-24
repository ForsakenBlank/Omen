package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A named set of permissions and settings. Only {@link AccessEditor} changes roles. */
public final class Role {
	public static final String ADMIN = "admin";
	public static final String DEFAULT = "default";
	static final int WHITE = 0xFFFFFF;

	private final String id;
	String name;
	int colour;
	/** Roles this one copies everything from. The first one counts most. */
	final List<String> inherits = new ArrayList<>();
	final Set<UUID> members = new LinkedHashSet<>();
	public final Grants grants = new Grants();
	public final SettingLayer settings = new SettingLayer();

	Role(String id, String name, int colour) {
		this.id = id;
		this.name = name;
		this.colour = colour;
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public int colour() {
		return this.colour;
	}

	public MutableComponent displayName() {
		return Component.literal(this.name).withColor(this.colour);
	}

	public List<String> inherits() {
		return List.copyOf(this.inherits);
	}

	public Set<UUID> members() {
		return Set.copyOf(this.members);
	}

	/** Everyone is in the Default role, so it has no list of members. */
	public boolean isDefault() {
		return this.id.equals(DEFAULT);
	}

	/** Built in roles can be changed, but not deleted. */
	public boolean isBuiltIn() {
		return this.isDefault() || this.id.equals(ADMIN);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("name", this.name);
		json.addProperty("colour", ColourType.INSTANCE.format(this.colour));

		JsonArray inheritJson = new JsonArray();
		this.inherits.forEach(inheritJson::add);
		json.add("inherits", inheritJson);

		JsonArray memberJson = new JsonArray();
		this.members.forEach(member -> memberJson.add(member.toString()));
		json.add("members", memberJson);

		json.add("permissions", this.grants.write());
		json.add("settings", this.settings.write());
		return json;
	}

	static Role read(JsonObject json, Problems problems) {
		Role role = new Role(
			json.get("id").getAsString(),
			json.get("name").getAsString(),
			Integer.parseInt(json.get("colour").getAsString().substring(1), 16));
		json.getAsJsonArray("inherits").forEach(id -> role.inherits.add(id.getAsString()));
		json.getAsJsonArray("members").forEach(id -> role.members.add(UUID.fromString(id.getAsString())));
		role.grants.read(json.getAsJsonObject("permissions"));
		role.settings.read(json.getAsJsonObject("settings"), "role " + role.id, problems);
		return role;
	}
}
