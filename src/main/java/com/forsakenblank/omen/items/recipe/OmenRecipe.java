package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.items.ItemRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/**
 * An own recipe the way Minecraft knows recipes. They extend Minecraft's own, so that the recipe book, crafters and players
 * without Omen take them for normal ones. Only the server ever has them.
 */
public interface OmenRecipe {
	OwnRecipe own();

	/** Makes the result, or nothing when it cannot be made. */
	default ItemStack make() {
		OmenServer omen = OmenServer.get();
		return omen == null ? ItemStack.EMPTY : this.own().plan().result().make(omen);
	}

	/**
	 * @param shown       the result for the recipe book
	 * @param ingredients what the recipe book shows for each part, in the same order. Null for empty places
	 */
	static Recipe<?> create(OwnRecipe own, ItemStack shown, List<@Nullable Ingredient> ingredients) {
		OwnRecipe.Plan plan = own.plan();
		Ingredient first = ingredients.stream().filter(Objects::nonNull).findFirst().orElseThrow();
		return switch (plan.kind()) {
			case SHAPED -> {
				Shape shape = Shape.of(plan.parts());
				List<Optional<Ingredient>> cells = new ArrayList<>();
				Shape.cells(plan.parts(), place -> cells.add(Optional.ofNullable(ingredients.get(place))));
				yield new Shaped(own, shape, new ShapedRecipePattern(shape.width(), shape.height(), cells, Optional.empty()), shown);
			}
			case SHAPELESS -> new Shapeless(own, shown, ingredients.stream().filter(Objects::nonNull).toList());
			case FURNACE -> new Smelting(own, first, shown);
			case BLAST_FURNACE -> new Blasting(own, first, shown);
			case SMOKER -> new Smoking(own, first, shown);
			case CAMPFIRE -> new Campfire(own, first, shown);
			case STONECUTTER -> new Stonecutting(own, first, shown);
		};
	}

	private static boolean fits(OwnRecipe own, SingleRecipeInput input) {
		Part part = own.plan().parts().getFirst();
		return part != null && part.test(input.item());
	}

	/** An Omen item leaves nothing behind, also when it is made of a bucket. */
	private static NonNullList<ItemStack> remainder(CraftingInput input) {
		NonNullList<ItemStack> left = CraftingRecipe.defaultCraftingReminder(input);

		for (int slot = 0; slot < left.size(); slot++) {
			if (ItemRules.isOmenItem(input.getItem(slot))) {
				left.set(slot, ItemStack.EMPTY);
			}
		}

		return left;
	}

	final class Shaped extends ShapedRecipe implements OmenRecipe {
		private final OwnRecipe own;
		private final Shape shape;

		private Shaped(OwnRecipe own, Shape shape, ShapedRecipePattern pattern, ItemStack shown) {
			super("", CraftingBookCategory.MISC, pattern, shown, false);
			this.own = own;
			this.shape = shape;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean matches(CraftingInput input, Level level) {
			return this.shape.matches(input);
		}

		@Override
		public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
			return this.make();
		}

		@Override
		public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
			return remainder(input);
		}
	}

	final class Shapeless extends ShapelessRecipe implements OmenRecipe {
		private final OwnRecipe own;
		private final List<Part> parts;

		private Shapeless(OwnRecipe own, ItemStack shown, List<Ingredient> ingredients) {
			super("", CraftingBookCategory.MISC, shown, ingredients);
			this.own = own;
			this.parts = own.plan().parts().stream().filter(Objects::nonNull).toList();
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(CraftingInput input, Level level) {
			return input.ingredientCount() == this.parts.size()
				&& Shape.pairs(this.parts, input.items().stream().filter(stack -> !stack.isEmpty()).toList(), Part::test);
		}

		@Override
		public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
			return this.make();
		}

		@Override
		public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
			return remainder(input);
		}
	}

	final class Smelting extends SmeltingRecipe implements OmenRecipe {
		private final OwnRecipe own;

		private Smelting(OwnRecipe own, Ingredient ingredient, ItemStack shown) {
			super("", CookingBookCategory.MISC, ingredient, shown, own.plan().experience(), own.plan().time());
			this.own = own;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(SingleRecipeInput input, Level level) {
			return fits(this.own, input);
		}

		@Override
		public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
			return this.make();
		}
	}

	final class Blasting extends BlastingRecipe implements OmenRecipe {
		private final OwnRecipe own;

		private Blasting(OwnRecipe own, Ingredient ingredient, ItemStack shown) {
			super("", CookingBookCategory.MISC, ingredient, shown, own.plan().experience(), own.plan().time());
			this.own = own;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(SingleRecipeInput input, Level level) {
			return fits(this.own, input);
		}

		@Override
		public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
			return this.make();
		}
	}

	final class Smoking extends SmokingRecipe implements OmenRecipe {
		private final OwnRecipe own;

		private Smoking(OwnRecipe own, Ingredient ingredient, ItemStack shown) {
			super("", CookingBookCategory.MISC, ingredient, shown, own.plan().experience(), own.plan().time());
			this.own = own;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(SingleRecipeInput input, Level level) {
			return fits(this.own, input);
		}

		@Override
		public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
			return this.make();
		}
	}

	final class Campfire extends CampfireCookingRecipe implements OmenRecipe {
		private final OwnRecipe own;

		private Campfire(OwnRecipe own, Ingredient ingredient, ItemStack shown) {
			super("", CookingBookCategory.MISC, ingredient, shown, own.plan().experience(), own.plan().time());
			this.own = own;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(SingleRecipeInput input, Level level) {
			return fits(this.own, input);
		}

		@Override
		public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
			return this.make();
		}
	}

	final class Stonecutting extends StonecutterRecipe implements OmenRecipe {
		private final OwnRecipe own;

		private Stonecutting(OwnRecipe own, Ingredient ingredient, ItemStack shown) {
			super("", ingredient, shown);
			this.own = own;
		}

		@Override
		public OwnRecipe own() {
			return this.own;
		}

		@Override
		public boolean showNotification() {
			return false;
		}

		@Override
		public boolean matches(SingleRecipeInput input, Level level) {
			return fits(this.own, input);
		}

		@Override
		public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
			return this.make();
		}
	}
}
