package com.forsakenblank.omen.items.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

import org.jspecify.annotations.Nullable;

/**
 * The ingredients of a shaped recipe without the empty rows and columns around them.
 *
 * @param cells from left to right and then down. Null is an empty place
 */
record Shape(int width, int height, List<@Nullable Part> cells) {
	/** Cuts it out of a whole crafting grid, which must not be empty. */
	static Shape of(List<@Nullable Part> grid) {
		int[] area = area(grid);
		List<@Nullable Part> cells = new ArrayList<>();
		cells(grid, place -> cells.add(grid.get(place)));
		return new Shape(area[2] - area[0] + 1, area[3] - area[1] + 1, cells);
	}

	/** Goes through the places of the grid that are left after cutting. */
	static void cells(List<@Nullable Part> grid, IntConsumer place) {
		int[] area = area(grid);

		for (int y = area[1]; y <= area[3]; y++) {
			for (int x = area[0]; x <= area[2]; x++) {
				place.accept(x + y * RecipeKind.GRID_WIDTH);
			}
		}
	}

	/** The first column and row with something in it, and then the last ones. */
	private static int[] area(List<@Nullable Part> grid) {
		int[] area = {RecipeKind.GRID_WIDTH, RecipeKind.GRID_WIDTH, 0, 0};

		for (int place = 0; place < grid.size(); place++) {
			if (grid.get(place) != null) {
				int x = place % RecipeKind.GRID_WIDTH;
				int y = place / RecipeKind.GRID_WIDTH;
				area[0] = Math.min(area[0], x);
				area[1] = Math.min(area[1], y);
				area[2] = Math.max(area[2], x);
				area[3] = Math.max(area[3], y);
			}
		}

		return area;
	}

	/** Like in Minecraft, it also works the other way around. */
	boolean matches(CraftingInput input) {
		return input.width() == this.width && input.height() == this.height
			&& (this.compare(place -> this.fits(input.getItem(place % this.width, place / this.width), place, false))
				|| this.compare(place -> this.fits(input.getItem(place % this.width, place / this.width), place, true)));
	}

	private boolean fits(ItemStack stack, int place, boolean mirrored) {
		Part part = this.cell(place, mirrored);
		return part == null ? stack.isEmpty() : part.test(stack);
	}

	private @Nullable Part cell(int place, boolean mirrored) {
		int x = place % this.width;
		return this.cells.get(mirrored ? this.width - 1 - x + place - x : place);
	}

	private boolean compare(IntPredicate test) {
		for (int place = 0; place < this.cells.size(); place++) {
			if (!test.test(place)) {
				return false;
			}
		}

		return true;
	}

	/** If the same items can make both. */
	boolean overlaps(Shape other) {
		return this.width == other.width && this.height == other.height && (this.overlaps(other, false) || this.overlaps(other, true));
	}

	private boolean overlaps(Shape other, boolean mirrored) {
		return this.compare(place -> {
			Part one = this.cell(place, mirrored);
			Part two = other.cells.get(place);
			return one == null ? two == null : two != null && one.overlaps(two);
		});
	}

	/** If every one of the first list can get another one of the second list that fits. Both lists are short. */
	static <A, B> boolean pairs(List<A> ones, List<B> others, BiPredicate<A, B> fits) {
		return ones.size() == others.size() && pairs(ones, others, fits, 0, new boolean[others.size()]);
	}

	private static <A, B> boolean pairs(List<A> ones, List<B> others, BiPredicate<A, B> fits, int next, boolean[] taken) {
		if (next == ones.size()) {
			return true;
		}

		for (int i = 0; i < others.size(); i++) {
			if (!taken[i] && fits.test(ones.get(next), others.get(i))) {
				taken[i] = true;

				if (pairs(ones, others, fits, next + 1, taken)) {
					return true;
				}

				taken[i] = false;
			}
		}

		return false;
	}
}
