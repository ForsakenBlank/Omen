package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.features.possess.Possession;

/**
 * What a mob does with a right click. Everyone who goes inside of one gets a new object, because some take a while. How long
 * it takes until the next one is in {@link PowerKind}.
 */
@FunctionalInterface
public interface Power {
	/** Does it. When it is refused, nobody has to wait. */
	void use(Possession inside) throws RefusedException;

	/** Every tick, also when it was never used. */
	default void tick(Possession inside) {
	}

	/** The player is leaving. The mob may be dead or gone already. */
	default void stop(Possession inside) {
	}
}
