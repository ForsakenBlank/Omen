package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

/** Several commands that run in order. Pins and keys only know its ID, so all of them follow when it is changed. */
public final class Macro {
	public static final int MAX_STEPS = 100;

	private final String id;
	/** Empty for the default name. */
	public String name = "";
	/** Null for the default icon. */
	public @Nullable Identifier icon;
	public List<Step> steps = List.of();

	public Macro() {
		this(UUID.randomUUID().toString());
	}

	private Macro(String id) {
		this.id = id;
	}

	/**
	 * One command.
	 *
	 * @param pause milliseconds between this command and the next one
	 */
	public record Step(String command, long pause) {
	}

	public String id() {
		return this.id;
	}

	public Component displayName() {
		return this.name.isEmpty() ? Text.tr("ui.kind.macro", "Macro") : Text.plain(this.name);
	}

	public Item displayIcon() {
		return this.icon == null ? defaultIcon() : BuiltInRegistries.ITEM.getOptional(this.icon).orElseGet(Macro::defaultIcon);
	}

	public static Item defaultIcon() {
		return Items.CHAIN_COMMAND_BLOCK;
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("name", this.name);

		if (this.icon != null) {
			json.addProperty("icon", this.icon.toString());
		}

		JsonArray steps = new JsonArray();

		for (Step step : this.steps) {
			JsonObject stepJson = new JsonObject();
			stepJson.addProperty("command", step.command);
			stepJson.addProperty("pause", step.pause);
			steps.add(stepJson);
		}

		json.add("steps", steps);
		return json;
	}

	static Macro read(JsonObject json) {
		Macro macro = new Macro(json.get("id").getAsString());
		macro.name = json.get("name").getAsString();
		macro.icon = json.has("icon") ? Identifier.tryParse(json.get("icon").getAsString()) : null;
		List<Step> steps = new ArrayList<>();

		for (JsonElement element : json.getAsJsonArray("steps")) {
			JsonObject step = element.getAsJsonObject();
			steps.add(new Step(step.get("command").getAsString(), Math.max(0, step.get("pause").getAsLong())));
		}

		macro.steps = List.copyOf(steps);
		return macro;
	}
}
