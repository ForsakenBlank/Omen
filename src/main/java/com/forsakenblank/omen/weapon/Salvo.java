package com.forsakenblank.omen.weapon;

/** What one strike puts in the world, a bit in every tick. */
@FunctionalInterface
public interface Salvo {
	/**
	 * Makes what is due now, as long as {@link Strike#hasRoom} says that there is room, and adds it with {@link Strike#add}. The
	 * rest waits for the next tick.
	 *
	 * @param ticks since the first one was due
	 * @return true when everything was made
	 */
	boolean fire(Strike strike, int ticks);
}
