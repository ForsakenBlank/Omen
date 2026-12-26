package com.forsakenblank.omen.bot.brain;

/**
 * How good a bot is, as numbers. What it does stays the same with all of them. What only some bots know is a {@link Trick}.
 *
 * @param thinkEvery  ticks between two thoughts
 * @param reaction    how many ticks behind it sees what others do
 * @param turn        the most degrees it turns in a tick
 * @param aimError    how many degrees off it can aim
 * @param pause       ticks it waits after its weapon is ready again
 * @param pauseSpread up to this many ticks more, at random
 * @param reachMargin how many blocks closer than needed it has to be before it hits
 * @param critical    how often it goes for a critical hit, from 0 to 1
 * @param strafe      how much it moves from side to side, from 0 to 1
 * @param block       how often it raises its shield after a hit, from 0 to 1
 * @param axe         how often it takes its axe against a shield, from 0 to 1
 * @param healBelow   the share of its health below which it eats
 * @param healDelay   ticks until it notices that
 * @param items       how often it thinks of using an item when that would help, from 0 to 1
 * @param memory      ticks until it gives up on someone it cannot see anymore
 * @param wits        how often it thinks of what clever players do, from 0 to 1, see {@link Caution}
 */
public record Skill(int thinkEvery, int reaction, float turn, float aimError, int pause, int pauseSpread, double reachMargin, float critical, float strafe,
		float block, float axe, float healBelow, int healDelay, float items, int memory, float wits) {
	/** How well it guesses where someone will be by the time that it reacted, from 0 to 1. */
	double foresight() {
		return Math.max(0, 1 - this.aimError / 10);
	}
}
