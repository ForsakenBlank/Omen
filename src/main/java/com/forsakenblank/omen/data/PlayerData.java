package com.forsakenblank.omen.data;

import com.forsakenblank.omen.feature.LimitState;
import com.forsakenblank.omen.feature.SavedAbility;
import com.forsakenblank.omen.features.homes.Home;
import com.forsakenblank.omen.features.voidchest.PageLabel;
import com.forsakenblank.omen.permission.Grants;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** What Omen saves for one player. Call {@link PlayerStore#changed} after changing anything. */
public final class PlayerData implements Savable {
	public final UUID id;
	/** The last name this player joined with. Empty if they never joined. */
	public String name = "";
	public final Grants grants = new Grants();
	public final SettingLayer settings = new SettingLayer();
	/** The level a player picked for a trait. 0 is off. Not in here means the highest level they have. */
	public final Map<String, Integer> traits = new LinkedHashMap<>();
	/** Cooldowns and charges by feature ID. */
	public final Map<String, LimitState> limits = new HashMap<>();
	/** Abilities to turn on again at the next login. */
	public final Map<String, SavedAbility> restore = new LinkedHashMap<>();
	/** The names and icons of pages of the Void chest, by page number. */
	public final Map<Integer, PageLabel> voidPages = new TreeMap<>();
	/** By the ID that is made from the name. */
	public final Map<String, Home> homes = new TreeMap<>();
	/** If they see through cloaks and disguises. Only counts with the permission for it. */
	public boolean seesHidden = true;
	private final JsonFile file;

	PlayerData(UUID id, JsonFile file, Problems problems) {
		this.id = id;
		this.file = file;
		JsonObject json = file.load();

		if (json != null) {
			this.read(json, file, problems);
		}
	}

	private void read(JsonObject json, JsonFile file, Problems problems) {
		try {
			this.name = json.get("name").getAsString();
			this.grants.read(json.getAsJsonObject("permissions"));
			this.settings.read(json.getAsJsonObject("settings"), "player " + this.name, problems);
			json.getAsJsonObject("traits").entrySet().forEach(entry -> this.traits.put(entry.getKey(), entry.getValue().getAsInt()));
			json.getAsJsonObject("limits").entrySet().forEach(entry -> this.limits.put(entry.getKey(), LimitState.read(entry.getValue().getAsJsonObject())));
			// Not in files from before phase 4.
			this.seesHidden = !json.has("seesHidden") || json.get("seesHidden").getAsBoolean();
			// Not in files from before phase 7.
			if (json.has("voidPages")) {
				json.getAsJsonObject("voidPages").entrySet().forEach(entry -> this.voidPages.put(Integer.parseInt(entry.getKey()), PageLabel.read(entry.getValue().getAsJsonObject())));
			}

			if (json.has("homes")) {
				json.getAsJsonObject("homes").entrySet().forEach(entry -> this.homes.put(entry.getKey(), Home.read(entry.getValue().getAsJsonObject())));
			}

			json.getAsJsonObject("restore").entrySet().forEach(entry -> this.restore.put(entry.getKey(), SavedAbility.read(entry.getValue().getAsJsonObject())));
		} catch (RuntimeException e) {
			this.grants.clear();
			this.settings.clear();
			this.traits.clear();
			this.limits.clear();
			this.restore.clear();
			this.voidPages.clear();
			this.homes.clear();
			this.seesHidden = true;
			file.keepBroken();
		}
	}

	public @Nullable LimitState limit(String feature) {
		return this.limits.get(feature);
	}

	@Override
	public void save() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.add("permissions", this.grants.write());
		json.add("settings", this.settings.write());

		JsonObject traitJson = new JsonObject();
		this.traits.forEach(traitJson::addProperty);
		json.add("traits", traitJson);

		JsonObject limitJson = new JsonObject();
		this.limits.forEach((feature, state) -> limitJson.add(feature, state.write()));
		json.add("limits", limitJson);

		JsonObject restoreJson = new JsonObject();
		this.restore.forEach((feature, saved) -> restoreJson.add(feature, saved.write()));
		json.add("restore", restoreJson);

		JsonObject pageJson = new JsonObject();
		this.voidPages.forEach((page, label) -> pageJson.add(String.valueOf(page), label.write()));
		json.add("voidPages", pageJson);

		JsonObject homeJson = new JsonObject();
		this.homes.forEach((id, home) -> homeJson.add(id, home.write()));
		json.add("homes", homeJson);

		json.addProperty("seesHidden", this.seesHidden);
		this.file.save(json);
	}
}
