package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.recipe.OwnRecipe;
import com.forsakenblank.omen.items.recipe.OwnRecipes;
import com.forsakenblank.omen.items.recipe.Part;
import com.forsakenblank.omen.items.recipe.RecipeKind;
import com.forsakenblank.omen.items.recipe.Result;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.setting.EnchantmentLevel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.Nullable;

/** A recipe while it is being edited. Nobody else knows about it until it is saved. */
final class RecipeDraft {
	private static final int LAST_PLAIN = 126;

	String name = "";
	RecipeKind kind;
	/** Always the whole grid. What cooks and cuts only uses the first place. */
	final @Nullable Part[] parts = new Part[RecipeKind.GRID];
	/** Empty when it makes an Omen item. Never the same object as one from the server. */
	ItemStack result = ItemStack.EMPTY;
	Part.@Nullable OmenRef makes;
	int time;
	float experience;
	int limit;

	RecipeDraft(RecipeKind kind) {
		this.kind = kind;
		this.time = kind.normalTime();
	}

	RecipeDraft(View.OwnRecipeInfo recipe) {
		this(recipe.kind());
		this.name = recipe.name();

		for (int place = 0; place < recipe.places().size() && place < this.parts.length; place++) {
			this.parts[place] = recipe.places().get(place).part();
		}

		this.result = recipe.result().copy();
		this.makes = recipe.makes().orElse(null);
		this.time = recipe.time();
		this.experience = recipe.experience();
		this.limit = recipe.limit();
	}

	/** Keeps the ingredients as far as they fit. */
	void change(RecipeKind kind) {
		if (this.kind.isCrafting() && !kind.isCrafting()) {
			Part first = Arrays.stream(this.parts).filter(part -> part != null).findFirst().orElse(null);
			Arrays.fill(this.parts, null);
			this.parts[0] = first;
		}

		if (kind.normalTime() != this.kind.normalTime()) {
			this.time = kind.normalTime();
		}

		this.kind = kind;
	}

	/** Takes everything about an item over. */
	void take(ItemStack stack) {
		this.result = stack.copy();
		this.makes = null;
	}

	void take(Item item) {
		// Another item cannot always have the same things.
		this.result = new ItemStack(item);
		this.makes = null;
	}

	void take(Part.OmenRef omen) {
		this.result = ItemStack.EMPTY;
		this.makes = omen;
	}

	// The parts of the result that can be edited

	String resultName() {
		Component name = this.result.get(DataComponents.CUSTOM_NAME);
		return name == null ? "" : name.getString();
	}

	void setResultName(String name) {
		if (name.isBlank()) {
			this.result.remove(DataComponents.CUSTOM_NAME);
		} else {
			this.result.set(DataComponents.CUSTOM_NAME, plain(name));
		}
	}

	List<String> lore() {
		return this.result.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(Component::getString).toList();
	}

	void setLore(List<String> lines) {
		this.result.set(DataComponents.LORE, new ItemLore(lines.stream().map(RecipeDraft::plain).toList()));
	}

	/** Without this it would be in italics. */
	private static Component plain(String text) {
		return Component.literal(text).withStyle(style -> style.withItalic(false));
	}

	private DataComponentType<ItemEnchantments> enchantmentType() {
		return this.result.is(Items.ENCHANTED_BOOK) ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
	}

	List<EnchantmentLevel> enchantments() {
		List<EnchantmentLevel> levels = new ArrayList<>();
		this.result.getOrDefault(this.enchantmentType(), ItemEnchantments.EMPTY).entrySet().forEach(entry ->
			entry.getKey().unwrapKey().ifPresent(key -> levels.add(new EnchantmentLevel(key.identifier(), entry.getIntValue()))));
		return levels;
	}

	void setEnchantments(ClientPacketListener connection, List<EnchantmentLevel> levels) {
		ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		var registry = connection.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		levels.forEach(level -> registry.get(level.enchantment()).ifPresent(enchantment -> all.set(enchantment, level.count())));
		this.result.set(this.enchantmentType(), all.toImmutable());
	}

	// Saving

	private OwnRecipe.Plan plan() throws RefusedException {
		List<@Nullable Part> places = Arrays.asList(this.parts).subList(0, this.kind.places());

		if (places.stream().allMatch(part -> part == null)) {
			throw new RefusedException(Text.tr("own_recipe.no_parts", "Pick what goes into the recipe first."));
		}

		if (this.makes == null && this.result.isEmpty()) {
			throw new RefusedException(Text.tr("own_recipe.no_result", "Pick what the recipe makes first."));
		}

		return new OwnRecipe.Plan(this.name, this.kind, places, this.makes == null ? new Result.OfItem(this.result) : new Result.OfOmen(this.makes), this.time, this.experience, this.limit);
	}

	/** The way the command reads it. */
	String write(ClientPacketListener connection) throws RefusedException {
		JsonElement json;

		try {
			json = OwnRecipes.writePlan(this.plan(), connection.registryAccess().createSerializationContext(JsonOps.INSTANCE));
		} catch (RuntimeException e) {
			throw new RefusedException(Text.tr("ui.own_recipe.bad_result", "This item cannot be saved: %s", String.valueOf(e.getMessage())));
		}

		// Commands cannot have every character in them, but JSON can write all of them with plain ones.
		StringBuilder plain = new StringBuilder();
		json.toString().chars().forEach(letter -> plain.append(letter > LAST_PLAIN ? String.format("\\u%04x", letter) : String.valueOf((char) letter)));
		return plain.toString();
	}
}
