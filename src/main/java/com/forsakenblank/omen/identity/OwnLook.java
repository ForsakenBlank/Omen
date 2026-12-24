package com.forsakenblank.omen.identity;

import java.util.function.IntSupplier;

/** What the player at this computer has on, for the effects that their own game makes by itself. Always 0 on a server. */
public final class OwnLook {
	private static IntSupplier cloak = () -> 0;
	private static IntSupplier silentStep = () -> 0;

	private OwnLook() {
	}

	/** Called while the game starts, on clients only. */
	public static void setClient(IntSupplier cloakLevel, IntSupplier silentStepLevel) {
		cloak = cloakLevel;
		silentStep = silentStepLevel;
	}

	public static int cloak() {
		return cloak.getAsInt();
	}

	public static int silentStep() {
		return silentStep.getAsInt();
	}
}
