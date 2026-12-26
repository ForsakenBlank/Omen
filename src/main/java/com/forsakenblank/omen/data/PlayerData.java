package com.forsakenblank.omen.data;

import com.forsakenblank.omen.feature.LimitState;
import com.forsakenblank.omen.feature.SavedAbility;
import com.forsakenblank.omen.features.homes.Home;
import com.forsakenblank.omen.features.recall.Mark;
import com.forsakenblank.omen.features.spectate.Away;
import com.forsakenblank.omen.features.voidchest.PageLabel;
import com.forsakenblank.omen.lives.OutState;
import com.forsakenblank.omen.moderation.Mute;
import com.forsakenblank.omen.permission.Grants;
import com.forsakenblank.omen.permission.TempGrant;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** What Omen saves for one player. Call {@link PlayerStore#changed} after changing anything. */
public final class PlayerData implements Savable {
	public final UUID id;
	/** The last name this player joined with. Empty if they never joined. */
	public String name = "";
	public final Grants grants = new Grants();
	/** Roles and features they have for a set time. */
	public final List<TempGrant> temporary = new ArrayList<>();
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
	/** The Recall Mark, or null. */
	public @Nullable Mark recall;
	/** If they see through cloaks and disguises. Only counts with the permission for it. */
	public boolean seesHidden = true;
	/** The lives left, or null when they never gained or lost one and have the starting number. */
	public @Nullable Integer lives;
	/** What was done to them because they are out of lives, or null. */
	public @Nullable OutState out;
	/** The most health they had when it was last looked at, in half hearts. 0 before the first look. */
	public double maxHealth;
	/** Half hearts that were given or taken by undoing entries of the life log. */
	public double heartChange;
	/** How they were before they started watching someone, or null when they are not. */
	public @Nullable Away away;
	/** Why they cannot chat, or null when they can. Can be over already. */
	public @Nullable Mute mute;
	/** The reasons of warnings they got while they were not here. */
	public final List<String> warnings = new ArrayList<>();
	/** The name they picked for themselves, or empty for their own. */
	public String nickname = "";
	/** The account whose skin they picked, or empty for their own. */
	public String skin = "";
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
			// Not in files from before phase 13.
			if (json.has("temporary")) {
				json.getAsJsonArray("temporary").forEach(entry -> this.temporary.add(TempGrant.read(entry.getAsJsonObject())));
			}

			// Not in files from before phase 4.
			this.seesHidden = !json.has("seesHidden") || json.get("seesHidden").getAsBoolean();
			// Not in files from before phase 7.
			if (json.has("voidPages")) {
				json.getAsJsonObject("voidPages").entrySet().forEach(entry -> this.voidPages.put(Integer.parseInt(entry.getKey()), PageLabel.read(entry.getValue().getAsJsonObject())));
			}

			if (json.has("homes")) {
				json.getAsJsonObject("homes").entrySet().forEach(entry -> this.homes.put(entry.getKey(), Home.read(entry.getValue().getAsJsonObject())));
			}

			// Not in files from before 1.1.0.
			if (json.has("recall")) {
				this.recall = Mark.read(json.getAsJsonObject("recall"));
			}

			// Not in files from before phase 9.
			if (json.has("lives")) {
				this.lives = json.get("lives").getAsInt();
			}

			if (json.has("out")) {
				this.out = OutState.read(json.getAsJsonObject("out"));
			}

			this.maxHealth = json.has("maxHealth") ? json.get("maxHealth").getAsDouble() : 0;
			this.heartChange = json.has("heartChange") ? json.get("heartChange").getAsDouble() : 0;

			// Not in files from before phase 10.
			if (json.has("away")) {
				this.away = Away.read(json.getAsJsonObject("away"));
			}

			// Not in files from before phase 12.
			if (json.has("mute")) {
				this.mute = Mute.read(json.getAsJsonObject("mute"));
			}

			if (json.has("warnings")) {
				json.getAsJsonArray("warnings").forEach(warning -> this.warnings.add(warning.getAsString()));
			}

			// Not in files from before 1.1.0.
			this.nickname = json.has("nickname") ? json.get("nickname").getAsString() : "";
			this.skin = json.has("skin") ? json.get("skin").getAsString() : "";

			json.getAsJsonObject("restore").entrySet().forEach(entry -> this.restore.put(entry.getKey(), SavedAbility.read(entry.getValue().getAsJsonObject())));
		} catch (RuntimeException e) {
			this.grants.clear();
			this.temporary.clear();
			this.settings.clear();
			this.traits.clear();
			this.limits.clear();
			this.restore.clear();
			this.voidPages.clear();
			this.homes.clear();
			this.recall = null;
			this.seesHidden = true;
			this.lives = null;
			this.out = null;
			this.maxHealth = 0;
			this.heartChange = 0;
			this.away = null;
			this.mute = null;
			this.warnings.clear();
			this.nickname = "";
			this.skin = "";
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

		if (!this.temporary.isEmpty()) {
			JsonArray temporaryJson = new JsonArray();
			this.temporary.forEach(grant -> temporaryJson.add(grant.write()));
			json.add("temporary", temporaryJson);
		}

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

		if (this.recall != null) {
			json.add("recall", this.recall.write());
		}

		if (this.lives != null) {
			json.addProperty("lives", this.lives);
		}

		if (this.out != null) {
			json.add("out", this.out.write());
		}

		if (this.away != null) {
			json.add("away", this.away.write());
		}

		if (this.mute != null) {
			json.add("mute", this.mute.write());
		}

		if (!this.warnings.isEmpty()) {
			JsonArray warningJson = new JsonArray();
			this.warnings.forEach(warningJson::add);
			json.add("warnings", warningJson);
		}

		if (!this.nickname.isEmpty()) {
			json.addProperty("nickname", this.nickname);
		}

		if (!this.skin.isEmpty()) {
			json.addProperty("skin", this.skin);
		}

		json.addProperty("maxHealth", this.maxHealth);
		json.addProperty("heartChange", this.heartChange);
		json.addProperty("seesHidden", this.seesHidden);
		this.file.save(json);
	}
}
