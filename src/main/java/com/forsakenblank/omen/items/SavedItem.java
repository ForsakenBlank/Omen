package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.data.Problems;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingLayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** An Omen item that an admin made, such as a stick that uses Blink. Change it through {@link ItemStore}. */
public final class SavedItem implements ItemEntry {
	private final String id;
	private final String key;
	private final SavedKind kind;
	String name;
	int revision;
	SettingLayer values = new SettingLayer();
	private @Nullable ItemLook look;

	SavedItem(String id, String key, SavedKind kind, String name) {
		this.id = id;
		this.key = key;
		this.kind = kind;
		this.name = name;
	}

	/**
	 * What the server told about an item, for the page in the UI. Nothing can be done with it.
	 *
	 * @param values by setting key and written as text
	 */
	public static SavedItem shown(SavedKind kind, String id, String name, Map<String, String> values) {
		SavedItem item = new SavedItem(id, "", kind, name);

		for (Setting<?> setting : kind.page().settings()) {
			if (values.containsKey(setting.key())) {
				item.put(setting, values.get(setting.key()));
			}
		}

		return item;
	}

	private <T> void put(Setting<T> setting, String text) {
		try {
			this.values.put(setting, setting.type().parse(text));
		} catch (RefusedException e) {
			// Then it has the default.
		}
	}

	@Override
	public SavedKind kind() {
		return this.kind;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String key() {
		return this.key;
	}

	@Override
	public String name() {
		return this.name;
	}

	@Override
	public int revision() {
		return this.revision;
	}

	public <T> T get(Setting<T> setting) {
		T value = this.values.get(setting);
		return value == null ? setting.defaultValue() : value;
	}

	/** Everything that is not the default. Only for {@link SavedKind#check}, which can put right what does not fit anymore. */
	public SettingLayer values() {
		return this.values;
	}

	/** If it has a value of its own. */
	public boolean isChanged(Setting<?> setting) {
		return this.values.has(setting);
	}

	/** Something is different, so the look is made again. */
	void changed() {
		this.revision++;
		this.look = null;
	}

	@Override
	public ItemLook look() {
		if (this.look == null) {
			List<Component> lines = new ArrayList<>();
			this.get(this.kind.common.lore).forEach(line -> lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY)));
			lines.addAll(this.kind.describe(this));
			this.look = new ItemLook(this.get(this.kind.common.item), Component.literal(this.name).withStyle(ChatFormatting.AQUA), List.copyOf(lines), this.get(this.kind.common.glint));
		}

		return this.look;
	}

	@Override
	public int uses() {
		return this.get(this.kind.common.uses);
	}

	@Override
	public long cooldown() {
		return this.kind.cooldown(this);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("id", this.id);
		json.addProperty("key", this.key);
		json.addProperty("kind", this.kind.id());
		json.addProperty("name", this.name);
		json.addProperty("revision", this.revision);
		json.add("settings", this.values.write());
		return json;
	}

	static SavedItem read(JsonObject json, SavedKind kind, Problems problems) {
		SavedItem item = new SavedItem(json.get("id").getAsString(), json.get("key").getAsString(), kind, json.get("name").getAsString());
		item.revision = json.get("revision").getAsInt();
		item.values.read(json.getAsJsonObject("settings"), kind.page()::find, "the item " + item.id, problems);
		return item;
	}
}
