package com.forsakenblank.omen.setting;

import net.minecraft.resources.Identifier;

/** @param count the level it has on an item */
public record EnchantmentLevel(Identifier enchantment, int count) implements Counted<EnchantmentLevel> {
	@Override
	public EnchantmentLevel withCount(int count) {
		return new EnchantmentLevel(this.enchantment, count);
	}

	@Override
	public WholeType countType() {
		return EnchantmentLevelType.LEVEL;
	}
}
