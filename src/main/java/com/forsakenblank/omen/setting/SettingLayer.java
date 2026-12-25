package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.data.Problems;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** The values that one player, one role or the server has changed. Everything else falls through to the next layer. */
public final class SettingLayer {
	private final Map<Setting<?>, Object> values = new LinkedHashMap<>();
	/** Values this version of Omen cannot use. They are kept, so that they are not lost. */
	private final Map<String, JsonElement> unusable = new LinkedHashMap<>();

	@SuppressWarnings("unchecked")
	public <T> @Nullable T get(Setting<T> setting) {
		return (T) this.values.get(setting);
	}

	public <T> void put(Setting<T> setting, T value) {
		this.unusable.remove(setting.id());
		this.values.put(setting, value);
	}

	public void remove(Setting<?> setting) {
		this.unusable.remove(setting.id());
		this.values.remove(setting);
	}

	public boolean has(Setting<?> setting) {
		return this.values.containsKey(setting);
	}

	public List<Setting<?>> changed() {
		return List.copyOf(this.values.keySet());
	}

	/** How many values this version of Omen cannot use. */
	public int unusable() {
		return this.unusable.size();
	}

	/** Another layer with the same values. */
	public SettingLayer copy() {
		SettingLayer copy = new SettingLayer();
		copy.values.putAll(this.values);
		copy.unusable.putAll(this.unusable);
		return copy;
	}

	public void clear() {
		this.values.clear();
		this.unusable.clear();
	}

	public void read(JsonObject json, String owner, Problems problems) {
		this.read(json, SettingRegistry::setting, owner, problems);
	}

	/** @param settings finds a setting by its full ID, for settings that are on none of the pages of the server */
	public void read(JsonObject json, Function<String, @Nullable Setting<?>> settings, String owner, Problems problems) {
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
			Setting<?> setting = settings.apply(entry.getKey());

			if (setting == null) {
				this.unusable.put(entry.getKey(), entry.getValue());
				continue;
			}

			try {
				this.values.put(setting, setting.type().fromJson(entry.getValue()));
			} catch (RefusedException e) {
				this.unusable.put(entry.getKey(), entry.getValue());
				problems.report("Setting " + setting.id() + " of " + owner + " is ignored: " + e.getMessage());
			}
		}
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		this.unusable.forEach(json::add);
		this.values.forEach((setting, value) -> json.add(setting.id(), toJson(setting, value)));
		return json;
	}

	@SuppressWarnings("unchecked")
	private static <T> JsonElement toJson(Setting<T> setting, Object value) {
		return setting.type().toJson((T) value);
	}
}
