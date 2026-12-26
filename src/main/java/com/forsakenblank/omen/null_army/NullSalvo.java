package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.weapon.Salvo;
import com.forsakenblank.omen.weapon.Strike;

/** One use of a horn or rod, from the click until all of its null members are there. */
abstract class NullSalvo implements Salvo {
	final OmenServer omen;
	final NullCall call;
	final int soldiers;
	final int commanders;

	NullSalvo(OmenServer omen, NullCall call, int soldiers, int commanders) {
		this.omen = omen;
		this.call = call;
		this.soldiers = soldiers;
		this.commanders = commanders;
		omen.army.expect(this);
	}

	/** How many have a place kept for them, because they come soon. */
	int expected() {
		return this.soldiers + this.commanders;
	}

	@Override
	public void ended(Strike strike, boolean stopped) {
		this.omen.army.expectNoMore(this);
	}
}
