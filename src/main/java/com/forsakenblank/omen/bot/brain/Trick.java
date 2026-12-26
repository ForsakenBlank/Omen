package com.forsakenblank.omen.bot.brain;

/** Things that only some bots know, however good they are at everything else. */
public enum Trick {
	/** Starts to sprint again right before a hit, which pushes others further away. */
	SPRINT_RESET,
	/** Stays just out of reach until its own weapon is ready. */
	SPACING,
	/** Does not waste hits on a raised shield, waits for the right moment, and raises its own when a hit comes. */
	TIMING,
	/** Starts with the axe and goes on with the sword, also in the middle of a fight. */
	WEAPON_SWAP,
	/** Throws ender pearls to catch someone, to get out of a hole, to get away, and before a deep fall ends. */
	PEARLS,
	/** Gets away to heal and comes back. */
	RETREAT,
	/** Picks who the bots around it fight. */
	LEAD,
	/** Takes off with an elytra and rockets, and comes down on its target with a mace. */
	DIVE,
	/** Shoots with a bow or crossbow, and stays away from its target. */
	SHOOT,
	/** Throws splash potions at those of its side who are hurt, and stays behind the others. */
	HEAL,
	/** Puts burning TNT minecarts at the feet of its target. */
	CARTS
}
