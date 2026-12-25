package com.forsakenblank.omen.items.recipe;

import com.forsakenblank.omen.Omen;

import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;

import org.jspecify.annotations.Nullable;

/**
 * ITM-03: a recipe that an admin made. Change it through {@link OwnRecipes}.
 *
 * @param key   what it is called in Minecraft, {@code omen:} and the ID
 * @param plan  what it is
 * @param made  how often it was made since the last reset
 */
public record OwnRecipe(String id, ResourceKey<Recipe<?>> key, Plan plan, int made) {
	/**
	 * Everything about a recipe that an admin picks.
	 *
	 * @param parts what goes in each place, from left to right and then down. Null is an empty place
	 * @param time  the cooking time in ticks. Only for what cooks
	 * @param limit how often it can be made in total, or 0 without a limit
	 */
	public record Plan(String name, RecipeKind kind, List<@Nullable Part> parts, Result result, int time, float experience, int limit) {
	}

	static OwnRecipe of(String id, Plan plan, int made) {
		return new OwnRecipe(id, ResourceKey.create(Registries.RECIPE, Omen.id(id)), plan, made);
	}

	public String name() {
		return this.plan.name;
	}

	/** If it was made as often as allowed. */
	public boolean isUsedUp() {
		return this.plan.limit > 0 && this.made >= this.plan.limit;
	}

	OwnRecipe withMade(int made) {
		return new OwnRecipe(this.id, this.key, this.plan, made);
	}

	OwnRecipe withPlan(Plan plan) {
		return new OwnRecipe(this.id, this.key, plan, this.made);
	}
}
