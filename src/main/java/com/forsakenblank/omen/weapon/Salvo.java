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

	/** Every tick of the delay, before anything is made. */
	default void waits(Strike strike, int age) {
	}

	/**
	 * The strike is over, whatever the reason. Everything of it that was still in the air is gone already.
	 *
	 * @param stopped if it was stopped before it was done, such as by a ceasefire
	 */
	default void ended(Strike strike, boolean stopped) {
	}
}
