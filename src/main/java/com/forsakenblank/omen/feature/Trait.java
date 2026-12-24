package com.forsakenblank.omen.feature;

import net.minecraft.server.level.ServerPlayer;

/** Something built into a player. It is always on while they have it, unless they turn it off themselves. */
public abstract non-sealed class Trait extends Feature {
	protected Trait(FeatureInfo info) {
		super(info, true, false);
	}

	/**
	 * The player has this trait from now on, or its level or settings changed. Can be called again at any time, so it must
	 * replace what it did before.
	 */
	protected void apply(ServerPlayer player, int level) {
	}

	/** The player no longer has this trait. Must undo everything {@code apply} did. */
	protected void remove(ServerPlayer player) {
	}

	/** The trait does its thing, such as one jump in the air. Started with {@link FeatureService#trigger}. */
	protected void triggered(Activation activation) {
	}
}
