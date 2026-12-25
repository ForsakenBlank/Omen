package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemRules;
import com.forsakenblank.omen.items.ItemTag;
import com.forsakenblank.omen.setting.RegistryType;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * What goes in one place of an own recipe: one of several vanilla items, or a certain Omen item.
 *
 * @param items empty when it is an Omen item
 * @param omen  the Omen item, or null
 */
public record Part(List<Item> items, @Nullable OmenRef omen) {
	public static final int MOST_ITEMS = 16;

	/** The kind and key of an Omen item, so that another one with the same name later on is not taken for it. */
	public record OmenRef(String kind, String key) {
		JsonObject write() {
			JsonObject json = new JsonObject();
			json.addProperty("omen", this.kind);
			json.addProperty("key", this.key);
			return json;
		}

		static @Nullable OmenRef read(JsonObject json) {
			return json.has("omen") ? new OmenRef(json.get("omen").getAsString(), json.get("key").getAsString()) : null;
		}
	}

	public static Part of(List<Item> items) throws RefusedException {
		List<Item> all = items.stream().distinct().toList();

		if (all.isEmpty() || all.size() > MOST_ITEMS) {
			throw new RefusedException(Text.tr("own_recipe.most_items", "One place can take 1 to %s different items.", MOST_ITEMS));
		}

		return new Part(all, null);
	}

	public static Part of(OmenRef omen) {
		return new Part(List.of(), omen);
	}

	/** Omen items only fit where they are asked for, whatever they are made of. */
	public boolean test(ItemStack stack) {
		if (this.omen == null) {
			return this.items.contains(stack.getItem()) && !ItemRules.isOmenItem(stack);
		}

		ItemTag tag = ItemTag.of(stack);
		return tag != null && tag.kind().equals(this.omen.kind) && tag.key().equals(this.omen.key);
	}

	/** If something fits in both. */
	boolean overlaps(Part other) {
		if (this.omen != null || other.omen != null) {
			return this.omen != null && this.omen.equals(other.omen);
		}

		return this.items.stream().anyMatch(other.items::contains);
	}

	public JsonElement write() {
		if (this.omen != null) {
			return this.omen.write();
		}

		JsonArray array = new JsonArray();
		this.items.forEach(item -> array.add(RegistryType.ITEM.format(item)));
		return array;
	}

	static Part read(JsonElement json) throws RefusedException {
		if (json.isJsonObject()) {
			OmenRef omen = OmenRef.read(json.getAsJsonObject());

			if (omen != null) {
				return of(omen);
			}
		}

		List<Item> items = new ArrayList<>();

		for (JsonElement item : json.getAsJsonArray()) {
			items.add(RegistryType.ITEM.parse(item.getAsString()));
		}

		return of(items);
	}
}
