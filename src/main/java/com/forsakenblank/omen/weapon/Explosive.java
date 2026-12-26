package com.forsakenblank.omen.weapon;

import net.minecraft.world.entity.Entity;

/** Something that a strike put in the world. Never saved with the world, so that nothing is left of it after a crash. */
public interface Explosive {
	/** A bubble holds it up, so it does not come down any further. */
	default void caught() {
	}

	/** If it can never hurt someone, whatever happens. Bots do not run from it then. */
	default boolean spares(Entity victim) {
		return false;
	}

	/** If strikes can hurt it, such as a creature. What only flies and goes off is safe from all of them. */
	default boolean isVulnerable() {
		return false;
	}
}
