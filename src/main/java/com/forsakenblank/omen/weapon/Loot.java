package com.forsakenblank.omen.weapon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What the blocks drop that one strike breaks. All of it is added up, and only put in the world at the end and in full stacks,
 * because thousands of single items would stop the server.
 */
final class Loot {
	private static final int MOST_STACKS = 100;
	private static final double SPREAD = 3;

	private final Map<Same, Integer> items = new LinkedHashMap<>();
	/** What was in chests and other containers. Comes first, because it is worth more than cobblestone. */
	private final Map<Same, Integer> contents = new LinkedHashMap<>();

	/** Tells items apart by everything but their amount. */
	private record Same(ItemStack item) {
		@Override
		public boolean equals(Object other) {
			return other instanceof Same same && ItemStack.isSameItemSameComponents(this.item, same.item);
		}

		@Override
		public int hashCode() {
			return ItemStack.hashItemAndComponents(this.item);
		}
	}

	void add(ItemStack stack, boolean wasInside) {
		if (!stack.isEmpty()) {
			(wasInside ? this.contents : this.items).merge(new Same(stack.copyWithCount(1)), stack.getCount(), Integer::sum);
		}
	}

	void spill(ServerLevel level, Vec3 place) {
		List<ItemStack> stacks = new ArrayList<>();
		split(this.contents, stacks);
		split(this.items, stacks);

		for (ItemStack stack : stacks) {
			ItemEntity item = new ItemEntity(level, place.x + level.random.triangle(0, SPREAD), place.y + 0.5, place.z + level.random.triangle(0, SPREAD), stack);
			item.setDefaultPickUpDelay();
			level.addFreshEntity(item);
		}

		this.contents.clear();
		this.items.clear();
	}

	private static void split(Map<Same, Integer> from, List<ItemStack> stacks) {
		from.forEach((same, count) -> {
			for (int left = count; left > 0 && stacks.size() < MOST_STACKS; ) {
				int size = Math.min(left, same.item.getMaxStackSize());
				stacks.add(same.item.copyWithCount(size));
				left -= size;
			}
		});
	}
}
