package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.setting.RegistryType;

import com.google.gson.JsonObject;

import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/**
 * What a player calls a page of their Void chest, and its picture. Kept with the player and not with the items, so that all
 * pages can be listed without loading them.
 *
 * @param name empty when it has none
 * @param icon the ID of an item, or empty
 */
public record PageLabel(String name, String icon) {
	static final PageLabel NONE = new PageLabel("", "");

	PageLabel withName(String name) {
		return new PageLabel(name, this.icon);
	}

	PageLabel withIcon(@Nullable Item item) {
		return new PageLabel(this.name, item == null ? "" : RegistryType.ITEM.format(item));
	}

	/** Null when it has none, or when its mod is missing. */
	public @Nullable Item item() {
		try {
			return this.icon.isEmpty() ? null : RegistryType.ITEM.parse(this.icon);
		} catch (RefusedException e) {
			return null;
		}
	}

	public JsonObject write() {
		JsonObject json = new JsonObject();
		json.addProperty("name", this.name);
		json.addProperty("icon", this.icon);
		return json;
	}

	public static PageLabel read(JsonObject json) {
		return new PageLabel(json.get("name").getAsString(), json.get("icon").getAsString());
	}
}
