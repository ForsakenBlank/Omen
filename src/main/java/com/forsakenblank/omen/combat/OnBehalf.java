package com.forsakenblank.omen.combat;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** A creature that fights for a player without belonging to them, such as a wolf of a super weapon. What it does counts as done by that player. */
public interface OnBehalf {
	/** Null while they are offline. */
	@Nullable ServerPlayer fightsFor();
}
