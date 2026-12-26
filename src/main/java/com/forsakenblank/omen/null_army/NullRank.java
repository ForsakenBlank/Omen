package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.Trick;
import com.forsakenblank.omen.setting.Choice;

import java.util.EnumSet;
import java.util.Set;

/** The two ranks of null members. What a commander can do more is in its {@link Trick}s. A role on top of that is a {@link NullStyle}. */
public enum NullRank implements Choice {
	/** They fight like an average player. */
	SOLDIER("soldier", "Soldier", EnumSet.noneOf(Trick.class)),
	/** They know everything about fighting with sword and axe, and lead the soldiers around them. */
	COMMANDER("commander", "Commander", EnumSet.of(Trick.SPRINT_RESET, Trick.SPACING, Trick.TIMING, Trick.WEAPON_SWAP, Trick.PEARLS, Trick.RETREAT, Trick.LEAD));

	private final String id;
	private final String label;
	private final Set<Trick> tricks;

	NullRank(String id, String label, Set<Trick> tricks) {
		this.id = id;
		this.label = label;
		this.tricks = tricks;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	Set<Trick> tricks() {
		return this.tricks;
	}
}
