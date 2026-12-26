package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.setting.Choice;

/** NUL-07: what a leader can tell their null members to do. */
public enum NullOrder implements Choice {
	/** They stay near their leader, and fight whoever attacks or is attacked by them. */
	FOLLOW("follow", "Follow"),
	/** They fight the one that their leader looks at, until that one is gone. */
	ATTACK("attack", "Attack"),
	EVERYONE("everyone", "Attack everyone near"),
	HOLD("hold", "Hold here"),
	FORMATION("formation", "Formation"),
	/** They follow, but do not fight, whatever happens. */
	STOP("stop", "Stop fighting"),
	/** They open portals and leave through them. Nothing brings them back. */
	LEAVE("leave", "Leave through portals"),
	AWAY("away", "Send away");

	private final String id;
	private final String label;

	NullOrder(String id, String label) {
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
}
