package com.forsakenblank.omen.features.voidchest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

import org.jspecify.annotations.Nullable;

/** Finds items by their name or ID in every page, also inside of shulker boxes and bundles. */
public final class VoidSearch {
	private static final int MOST_FOUND = 100;
	/** Boxes in bundles in boxes. Nobody needs more than this. */
	private static final int DEEPEST = 4;

	private final List<String> words;
	private final Map<Key, Integer> counts = new LinkedHashMap<>();

	/** @param inside the name of the box or bundle it is in, or null */
	private record Key(int page, Item item, Component name, @Nullable Component inside) {
	}

	/** @param inside the name of the box or bundle it is in, or null */
	public record Found(int page, Item item, Component name, @Nullable Component inside, int count) {
	}

	private VoidSearch(String text) {
		this.words = List.of(text.trim().toLowerCase(Locale.ROOT).split("\\s+"));
	}

	static List<Found> find(List<VoidPage> pages, String text) {
		VoidSearch search = new VoidSearch(text);

		for (VoidPage page : pages) {
			page.getItems().forEach(stack -> search.look(page.number(), stack, null, 0));
		}

		List<Found> found = new ArrayList<>();
		search.counts.forEach((key, count) -> {
			if (found.size() < MOST_FOUND) {
				found.add(new Found(key.page, key.item, key.name, key.inside, count));
			}
		});
		return found;
	}

	private void look(int page, ItemStack stack, @Nullable Component inside, int depth) {
		if (stack.isEmpty()) {
			return;
		}

		Component name = stack.getHoverName();

		if (this.matches(stack, name)) {
			this.counts.merge(new Key(page, stack.getItem(), name, inside), stack.getCount(), Integer::sum);
		}

		if (depth < DEEPEST) {
			ItemContainerContents box = stack.get(DataComponents.CONTAINER);
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);

			if (box != null) {
				box.nonEmptyItems().forEach(content -> this.look(page, content, name, depth + 1));
			}

			if (bundle != null) {
				bundle.items().forEach(content -> this.look(page, content, name, depth + 1));
			}
		}
	}

	/** With underscores and spaces meaning the same, so that both {@code iron ingot} and {@code iron_ingot} work. */
	private boolean matches(ItemStack stack, Component name) {
		String id = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
		String text = (name.getString() + " " + stack.getItemName().getString() + " " + id + " " + id.replace('_', ' ')).toLowerCase(Locale.ROOT);
		return this.words.stream().allMatch(text::contains);
	}
}
