package com.forsakenblank.omen.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

import org.jspecify.annotations.Nullable;

/** An item together with everything that is inside of it, such as in shulker boxes and bundles. */
public final class ItemTree {
	/** Boxes in bundles in boxes. Nobody needs more than this. */
	private static final int DEEPEST = 6;

	private ItemTree() {
	}

	@FunctionalInterface
	public interface Visitor {
		/**
		 * @param stack must not be changed
		 * @param inside the box or bundle it is in, or null
		 */
		void visit(ItemStack stack, @Nullable ItemStack inside);
	}

	public static void visit(ItemStack stack, Visitor visitor) {
		visit(stack, null, visitor, 0);
	}

	private static void visit(ItemStack stack, @Nullable ItemStack inside, Visitor visitor, int depth) {
		if (stack.isEmpty()) {
			return;
		}

		visitor.visit(stack, inside);

		if (depth < DEEPEST) {
			ItemContainerContents box = stack.get(DataComponents.CONTAINER);
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);

			if (box != null) {
				box.nonEmptyItems().forEach(content -> visit(content, stack, visitor, depth + 1));
			}

			if (bundle != null) {
				bundle.items().forEach(content -> visit(content, stack, visitor, depth + 1));
			}
		}
	}

	/**
	 * Lets something change the stack and everything in it. What is inside of an item cannot be changed in place, so boxes and
	 * bundles get new contents when something in them changed.
	 *
	 * @param change gives true when it changed what it got
	 * @return if anything changed
	 */
	public static boolean edit(ItemStack stack, Predicate<ItemStack> change) {
		return edit(stack, change, 0);
	}

	private static boolean edit(ItemStack stack, Predicate<ItemStack> change, int depth) {
		if (stack.isEmpty()) {
			return false;
		}

		boolean changed = change.test(stack);

		if (depth < DEEPEST) {
			ItemContainerContents box = stack.get(DataComponents.CONTAINER);
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);

			if (box != null) {
				// Empty slots stay where they are.
				List<ItemStack> contents = box.stream().toList();

				if (editAll(contents, change, depth)) {
					stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
					changed = true;
				}
			}

			if (bundle != null) {
				List<ItemStack> contents = new ArrayList<>(bundle.itemCopyStream().toList());

				if (editAll(contents, change, depth)) {
					stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
					changed = true;
				}
			}
		}

		return changed;
	}

	private static boolean editAll(List<ItemStack> contents, Predicate<ItemStack> change, int depth) {
		boolean changed = false;

		for (ItemStack content : contents) {
			changed |= edit(content, change, depth + 1);
		}

		return changed;
	}

	/** How many of an item there are, in the stack and in everything inside of it. */
	public static int count(ItemStack stack, Item item) {
		int[] count = new int[1];
		visit(stack, (found, inside) -> {
			if (found.is(item)) {
				count[0] += found.getCount();
			}
		});
		return count[0];
	}
}
