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

	/** Does it, or turns it on. */
	protected abstract void start(Activation activation);

	/** The only way out. Must always leave the player completely normal, whatever the reason. */
	protected void stop(Activation activation, StopReason reason) {
	}

	/** Every tick while it is on. */
	protected void tick(Activation activation) {
	}
}
