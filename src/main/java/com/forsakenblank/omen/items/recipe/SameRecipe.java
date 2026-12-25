package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.core.OmenServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import org.jspecify.annotations.Nullable;

/**
 * Finds a recipe that the same items already make something with, because Minecraft would only ever use one of the two.
 * Recipes that are switched off do not count.
 */
final class SameRecipe {
	private final OmenServer omen;
	private final ServerLevel level;
	private final OwnRecipe.Plan plan;
	private final @Nullable ResourceKey<Recipe<?>> self;
	private final List<Part> parts;

	/** @param self the recipe that is being changed, or null for a new one */
	SameRecipe(OmenServer omen, OwnRecipe.Plan plan, @Nullable ResourceKey<Recipe<?>> self) {
		this.omen = omen;
		this.level = omen.server.overworld();
		this.plan = plan;
		this.self = self;
		this.parts = plan.parts().stream().filter(Objects::nonNull).toList();
	}

	/** The name of the other one, or null when there is none. */
	@Nullable Component find() {
		for (RecipeHolder<?> holder : this.omen.server.getRecipeManager().getRecipes()) {
			if (!holder.id().equals(this.self) && !this.omen.recipes.isListed(holder.id().identifier()) && this.isSame(holder.value())) {
				return this.omen.recipes.nameOf(holder.id());
			}
		}

		return null;
	}

	private boolean isSame(Recipe<?> other) {
		if (this.plan.kind().isCrafting()) {
			return other instanceof CraftingRecipe crafting && this.isSameCrafting(crafting);
		}

		if (other.getType() != type(this.plan.kind()) || !(other instanceof SingleItemRecipe single)) {
			return false;
		}

		Part input = single instanceof OmenRecipe own ? own.own().plan().parts().getFirst() : partOf(single.input());

		if (input == null || !input.overlaps(this.parts.getFirst())) {
			return false;
		}

		// In a stonecutter one item can become many things.
		return this.plan.kind() != RecipeKind.STONECUTTER || this.plan.result().isSame(single instanceof OmenRecipe own
			? own.own().plan().result()
			: new Result.OfItem(single.assemble(new SingleRecipeInput(ItemStack.EMPTY), this.level.registryAccess())));
	}

	private static RecipeType<?> type(RecipeKind kind) {
		return switch (kind) {
			case SHAPED, SHAPELESS -> RecipeType.CRAFTING;
			case FURNACE -> RecipeType.SMELTING;
			case BLAST_FURNACE -> RecipeType.BLASTING;
			case SMOKER -> RecipeType.SMOKING;
			case CAMPFIRE -> RecipeType.CAMPFIRE_COOKING;
			case STONECUTTER -> RecipeType.STONECUTTING;
		};
	}

	private static Part partOf(Ingredient ingredient) {
		return new Part(ingredient.items().map(Holder::value).toList(), null);
	}

	private boolean isSameCrafting(CraftingRecipe other) {
		if (other.isSpecial()) {
			return this.isSameSpecial(other);
		}

		Shape shape = null;
		List<Part> loose;

		if (other instanceof OmenRecipe own) {
			OwnRecipe.Plan theirs = own.own().plan();
			shape = theirs.kind() == RecipeKind.SHAPED ? Shape.of(theirs.parts()) : null;
			loose = theirs.parts().stream().filter(Objects::nonNull).toList();
		} else if (other instanceof ShapedRecipe shaped) {
			List<@Nullable Part> cells = new ArrayList<>();
			shaped.getIngredients().forEach(cell -> cells.add(cell.map(SameRecipe::partOf).orElse(null)));
			shape = new Shape(shaped.getWidth(), shaped.getHeight(), cells);
			loose = cells.stream().filter(Objects::nonNull).toList();
		} else {
			loose = other.placementInfo().ingredients().stream().map(SameRecipe::partOf).toList();
		}

		// Two with a shape only get in each other's way when the shape is the same.
		return shape != null && this.plan.kind() == RecipeKind.SHAPED
			? Shape.of(this.plan.parts()).overlaps(shape)
			: Shape.pairs(this.parts, loose, Part::overlaps);
	}

	/** Recipes such as dyeing armour only say if they work with certain items, so they are asked with every item that can go in. */
	private boolean isSameSpecial(CraftingRecipe other) {
		if (this.parts.stream().anyMatch(part -> part.omen() != null)) {
			return false;
		}

		int most = this.parts.stream().mapToInt(part -> part.items().size()).max().orElse(0);

		for (int i = 0; i < most; i++) {
			List<ItemStack> grid = new ArrayList<>();

			for (Part part : this.plan.parts()) {
				List<Item> items = part == null ? List.of() : part.items();
				grid.add(items.isEmpty() ? ItemStack.EMPTY : new ItemStack(items.get(i % items.size())));
			}

			if (other.matches(CraftingInput.of(RecipeKind.GRID_WIDTH, RecipeKind.GRID_WIDTH, grid), this.level)) {
				return true;
			}
		}

		return false;
	}
}
