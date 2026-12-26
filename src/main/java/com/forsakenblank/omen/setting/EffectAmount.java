package com.forsakenblank.omen.setting;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * A potion effect that something gets.
 *
 * @param effect   as its holder, because the effect itself is not there yet while the game starts, when settings are made
 * @param strength starting at 1
 * @param time     in milliseconds, or 0 for as long as it is there
 */
public record EffectAmount(Holder<MobEffect> effect, int strength, long time) {
	private static final int MILLISECONDS_PER_TICK = 50;

	/** A new one for one creature. */
	public MobEffectInstance create() {
		int ticks = this.time == 0 ? MobEffectInstance.INFINITE_DURATION : (int) Math.max(1, this.time / MILLISECONDS_PER_TICK);
		return new MobEffectInstance(this.effect, ticks, this.strength - 1);
	}
}
