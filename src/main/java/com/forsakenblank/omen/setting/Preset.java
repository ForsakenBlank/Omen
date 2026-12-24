package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;

import java.util.List;
import java.util.function.UnaryOperator;

import com.google.gson.JsonObject;

/** All settings of the server under a name. Only {@link PresetStore} changes presets. */
public final class Preset implements Savable {
	static final List<UnaryOperator<JsonObject>> UPGRADES = List.of();

	private final String id;
	String name;
	/** What differs from the defaults. */
	SettingLayer settings;
	final JsonFile file;

	Preset(String id, String name, SettingLayer settings, JsonFile file) {
		this.id = id;
		this.name = name;
		this.settings = settings;
		this.file = file;
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public SettingLayer settings() {
		return this.settings;
	}

	private JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.add("settings", this.settings.write());
		return json;
	}

	/** The same text as in its file, for using it somewhere else. */
	public String text() {
		return JsonFile.text(this.write(), UPGRADES);
	}

	@Override
	public void save() {
		this.file.save(this.write());
	}
}
