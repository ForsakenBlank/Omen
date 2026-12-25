package com.forsakenblank.omen.setting;

import net.minecraft.resources.Identifier;

/** @param count the highest level, where 0 is not allowed at all */
public record EnchantmentCap(Identifier enchantment, int count) implements Counted<EnchantmentCap> {
	@Override
	public EnchantmentCap withCount(int count) {
		return new EnchantmentCap(this.enchantment, count);
	}

	@Override
	public WholeType countType() {
		return EnchantmentCapType.LEVEL;
	}
}
