package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.null_army.NullRank;
import com.forsakenblank.omen.setting.Choice;

/** Which kinds of null members may use a move. Next to that it is chosen by their style. */
public enum MoveRank implements Choice {
	SOLDIER("soldier", "Soldiers"),
	COMMANDER("commander", "Commanders"),
	BOSS("boss", "The boss");

	private final String id;
	private final String label;

	MoveRank(String id, String label) {
		this.id = id;
		this.label = label;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	static MoveRank of(NullMember member) {
		return member.isBoss() ? BOSS : member.rank() == NullRank.COMMANDER ? COMMANDER : SOLDIER;
	}
}
