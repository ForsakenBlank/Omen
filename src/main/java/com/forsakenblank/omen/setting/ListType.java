package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/** A list of another type, typed with commas in between. "none" is an empty list. */
public final class ListType<E> extends SettingType<List<E>> {
	private static final String EMPTY = "none";

	public final SettingType<E> entry;
	public final int maxSize;
	private final Function<E, Object> key;

	/** @param key two entries with the same key cannot both be in the list */
	public ListType(String id, SettingType<E> entry, int maxSize, Function<E, Object> key) {
		super(id);
		this.entry = entry;
		this.maxSize = maxSize;
		this.key = key;
	}

	public static ListType<Item> items(int maxSize) {
		return new ListType<>("item_list", RegistryType.ITEM, maxSize, item -> item);
	}

	public static ListType<ItemAmount> itemAmounts(int maxSize) {
		return new ListType<>("item_amount_list", ItemAmountType.INSTANCE, maxSize, ItemAmount::item);
	}

	public static ListType<EntityType<?>> entities(int maxSize) {
		return new ListType<>("entity_list", RegistryType.ENTITY, maxSize, entity -> entity);
	}

	@Override
	public List<E> parse(String text) throws RefusedException {
		if (text.isBlank() || text.trim().equalsIgnoreCase(EMPTY)) {
			return List.of();
		}

		List<E> entries = new ArrayList<>();

		for (String part : text.split(",")) {
			entries.add(this.entry.parse(part.trim()));
		}

		return this.check(entries);
	}

	private List<E> check(List<E> entries) throws RefusedException {
		if (entries.size() > this.maxSize) {
			throw new RefusedException(Text.tr("list.too_long", "This list can have at most %s entries.", this.maxSize));
		}

		Set<Object> keys = new HashSet<>();

		for (E entry : entries) {
			if (!keys.add(this.key.apply(entry))) {
				throw new RefusedException(Text.tr("list.double", "%s is in the list twice.", this.entry.format(entry)));
			}
		}

		return List.copyOf(entries);
	}

	/** The list with one more entry. */
	public List<E> add(List<E> list, String text) throws RefusedException {
		List<E> result = new ArrayList<>(list);
		result.add(this.entry.parse(text));
		return this.check(result);
	}

	/** The list without one entry, given as its number starting at 1 or as the entry itself. */
	public List<E> remove(List<E> list, String text) throws RefusedException {
		List<E> result = new ArrayList<>(list);

		if (text.trim().matches("\\d{1,4}")) {
			int index = Integer.parseInt(text.trim()) - 1;

			if (index < 0 || index >= list.size()) {
				throw new RefusedException(Text.tr("list.no_number", "There is no entry number %s. The list has %s.", text.trim(), list.size()));
			}

			result.remove(index);
			return List.copyOf(result);
		}

		E typed = this.entry.parse(text);
		Object removed = this.key.apply(typed);

		// Lists that can have the same entry twice have no keys that are the same.
		if (!result.removeIf(entry -> entry.equals(typed) || this.key.apply(entry).equals(removed))) {
			throw new RefusedException(Text.tr("list.not_in", "%s is not in the list.", text.trim()));
		}

		return List.copyOf(result);
	}

	@Override
	public String format(List<E> value) {
		return value.isEmpty() ? EMPTY : value.stream().map(this.entry::format).collect(Collectors.joining(", "));
	}

	@Override
	public Component describe() {
		return Text.tr("type.list", "none, or a list with commas in between, where each entry is %s", this.entry.describe());
	}

	@Override
	public JsonElement toJson(List<E> value) {
		JsonArray array = new JsonArray();
		value.forEach(entry -> array.add(this.entry.toJson(entry)));
		return array;
	}

	@Override
	public List<E> fromJson(JsonElement json) throws RefusedException {
		if (!json.isJsonArray()) {
			throw this.refuse(json.toString());
		}

		List<E> entries = new ArrayList<>();

		for (JsonElement element : json.getAsJsonArray()) {
			entries.add(this.entry.fromJson(element));
		}

		return this.check(entries);
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		int start = typed.lastIndexOf(',') + 1;

		while (start < typed.length() && typed.charAt(start) == ' ') {
			start++;
		}

		return this.entry.suggest(builder.createOffset(builder.getStart() + start));
	}
}
