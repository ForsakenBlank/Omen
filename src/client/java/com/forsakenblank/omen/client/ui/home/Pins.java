package com.forsakenblank.omen.client.ui.home;

import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.Pin;
import com.forsakenblank.omen.client.state.PinTarget;

/** Changes to Home that other tabs can make. */
public final class Pins {
	private Pins() {
	}

	/** Puts something in the first free place on Home. */
	public static void add(PinTarget target) {
		ClientData.PINS.add(new Pin(target, HomeLayout.firstFree()));
		ClientData.changed();
	}
}
