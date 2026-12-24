package com.forsakenblank.omen.feature;

/** Something a player activates. It either happens at once, or stays on until it is stopped. */
public abstract non-sealed class Ability extends Feature {
	private final boolean sustained;

	/** @param sustained true when it stays on, false when it happens at once */
	protected Ability(FeatureInfo info, boolean sustained) {
		super(info, true, sustained);
		this.sustained = sustained;
	}

	public final boolean sustained() {
		return this.sustained;
	}

	/**
	 * A player is about to join, and this will be on again right after. Nobody has been told about the player yet, so what
	 * others must not see has to be hidden here. {@code start} still comes.
	 */
	protected void joining(Activation activation) {
	}

	/** Does it, or turns it on. */
	protected abstract void start(Activation activation);

	/** The only way out. Must always leave the player completely normal, whatever the reason. */
	protected void stop(Activation activation, StopReason reason) {
	}

	/** Every tick while it is on. */
	protected void tick(Activation activation) {
	}
}
