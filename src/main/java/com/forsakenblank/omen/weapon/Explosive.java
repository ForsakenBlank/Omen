package com.forsakenblank.omen.weapon;

/** Something that a strike put in the world. Never saved with the world, so that nothing is left of it after a crash. No strike hurts it. */
public interface Explosive {
	/** A bubble holds it up, so it does not come down any further. */
	default void caught() {
	}
}
