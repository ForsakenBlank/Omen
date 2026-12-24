package com.forsakenblank.omen.feature;

import net.minecraft.server.level.ServerPlayer;

/**
 * Something built into a player. It is always on while they have it, unless they turn it off themselves.
 *
 * <p>Some traits do nothing until the player does something, such as a jump in the air. One such use starts with
 * {@link FeatureService#trigger} and lasts until {@link FeatureService#finish}. The debuffs of these traits belong to the
 * use, and not to having the trait.
 */
public abstract non-sealed class Trait extends Feature {
	private final boolean used;

	protected Trait(FeatureInfo info) {
		this(info, false);
	}

	/** @param used true when it only does something while the player uses it */
	protected Trait(FeatureInfo info, boolean used) {
		super(info, true, false);
		this.used = used;
	}

	public final boolean used() {
		return this.used;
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

	/** Every tick while the player has this trait. Keep it cheap, because it runs for everyone who has it. */
	protected void tick(ServerPlayer player, int level) {
	}

	/** The trait does its thing, such as one jump in the air. Started with {@link FeatureService#trigger}, or by a player who gave options. */
	protected void triggered(Activation activation) {
	}

	/** If it is doing something right now. Time only counts for debuffs while it does. */
	protected boolean busy(ServerPlayer player) {
		return true;
	}

	/** The panic button or a lockdown ended a use in the middle. */
	protected void interrupted(ServerPlayer player) {
	}
}
