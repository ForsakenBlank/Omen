package com.forsakenblank.omen.features.homes;

import com.google.gson.JsonObject;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A place that a player saved, with the way they looked. */
public record Home(String name, ResourceKey<Level> world, Vec3 place, float yaw, float pitch) {
	public static Home here(String name, ServerPlayer player) {
		return new Home(name, player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
	}

	/** Such as {@code the_nether}, with the namespace when it is from a mod or data pack. */
	public String worldName() {
		return this.world.identifier().toShortString();
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.addProperty("world", this.world.identifier().toString());
		json.addProperty("x", this.place.x);
		json.addProperty("y", this.place.y);
		json.addProperty("z", this.place.z);
		json.addProperty("yaw", this.yaw);
		json.addProperty("pitch", this.pitch);
		return json;
	}

	public static Home read(JsonObject json) {
		return new Home(
			json.get("name").getAsString(),
			ResourceKey.create(Registries.DIMENSION, Identifier.parse(json.get("world").getAsString())),
			new Vec3(json.get("x").getAsDouble(), json.get("y").getAsDouble(), json.get("z").getAsDouble()),
			json.get("yaw").getAsFloat(),
			json.get("pitch").getAsFloat());
	}
}
