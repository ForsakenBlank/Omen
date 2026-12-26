package com.forsakenblank.omen.null_army;

import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * What all null members have in common that came at the same time.
 *
 * @param caller  who called them, or null when nobody did. Only {@link NullArmy#leaderIdOf} decides if they lead them
 * @param item    the ID of the horn or rod that called them, or null
 * @param stays   for how many ticks they stay, or 0 for until they are sent away
 * @param players if they fight players for their leader
 * @param mobs    if they fight mobs for their leader
 * @param team    if they fight people on the team of their leader
 * @param raid    the raid they belong to, or null
 * @param boss    the boss that they came with and follow, also for the boss itself. Null in a raid
 */
record NullCall(@Nullable UUID caller, @Nullable UUID item, int stays, boolean players, boolean mobs, boolean team, @Nullable NullRaid raid, @Nullable NullBoss boss) {
	/** Made by an admin, without a horn. */
	static NullCall by(@Nullable ServerPlayer caller) {
		return new NullCall(caller == null ? null : caller.getUUID(), null, 0, true, true, false, null, null);
	}

	static NullCall of(NullRaid raid) {
		return new NullCall(null, null, 0, true, true, false, raid, null);
	}

	static NullCall of(NullBoss boss) {
		return new NullCall(null, null, 0, true, true, false, null, boss);
	}
}
