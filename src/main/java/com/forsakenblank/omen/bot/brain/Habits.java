package com.forsakenblank.omen.bot.brain;

/**
 * How a bot uses what only some of them know, see {@link Trick#DIVE}, {@link Trick#SHOOT}, {@link Trick#HEAL} and
 * {@link Trick#CARTS}. How well it does that is in its {@link Skill}. Times are in ticks.
 *
 * @param diveHeight  how many blocks above its target a dive starts
 * @param divePause   from the end of a dive until it takes off again
 * @param bowDistance how many blocks away from its target it stays with a bow
 * @param helpsBelow  the share of their health below which it helps others
 * @param potionPause between two potions
 * @param cartPause   between two carts
 * @param cartFuse    until a cart goes off
 */
public record Habits(int diveHeight, int divePause, int bowDistance, float helpsBelow, int potionPause, int cartPause, int cartFuse) {
	public static final Habits NORMAL = new Habits(16, 120, 16, 0.7F, 40, 100, 16);
}
