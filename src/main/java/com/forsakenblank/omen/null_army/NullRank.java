package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.Trick;
import com.forsakenblank.omen.setting.Choice;

import java.util.EnumSet;
import java.util.Set;

/** The two ranks of null members. What a commander can do more is in its {@link Trick}s. */
public enum NullRank implements Choice {
	/** They fight like an average player. */
	SOLDIER("soldier", "Soldier", EnumSet.noneOf(Trick.class)),
	/** They know everything there is, and lead the soldiers around them. */
	COMMANDER("commander", "Commander", EnumSet.allOf(Trick.class));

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
