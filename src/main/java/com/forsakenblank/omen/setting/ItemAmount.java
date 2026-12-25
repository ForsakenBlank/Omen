package com.forsakenblank.omen.setting;

import net.minecraft.world.item.Item;

public record ItemAmount(Item item, int count) implements Counted<ItemAmount> {
	@Override
	public ItemAmount withCount(int count) {
		return new ItemAmount(this.item, count);
	}

	@Override
	public WholeType countType() {
		return ItemAmountType.COUNT;
	}
}
