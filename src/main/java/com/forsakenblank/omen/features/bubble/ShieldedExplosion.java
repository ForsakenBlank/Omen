package com.forsakenblank.omen.features.bubble;

import net.minecraft.core.BlockPos;

/** Every explosion on the server. Asks the bubbles near it once, before it does anything. */
public interface ShieldedExplosion {
	/** If a bubble is between the middle of the explosion and this block. */
	boolean omen$isShielded(BlockPos pos);

	/** After everything else of the explosion, because a bubble that bursts still held this one back. */
	void omen$payShields();
}
