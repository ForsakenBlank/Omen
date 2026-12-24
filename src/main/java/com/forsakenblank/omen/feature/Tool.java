package com.forsakenblank.omen.feature;

/** Something practical, such as storage. Tools have no cooldown, cost or debuffs. */
public abstract non-sealed class Tool extends Feature {
	protected Tool(FeatureInfo info) {
		super(info, false, false);
	}

	protected abstract void use(Activation activation);
}
