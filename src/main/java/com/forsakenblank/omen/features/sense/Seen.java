package com.forsakenblank.omen.features.sense;

import com.forsakenblank.omen.core.OmenServer;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Who is a player as far as someone can tell. Every ability that finds players goes through here, so that none of them
 * finds someone who is hidden or disguised as a mob. Decoys and test dummies are in it, because they look like players.
 */
public final class Seen {
	private Seen() {
	}

	/** Everyone but the viewer, in all worlds. */
	public static List<LivingEntity> by(OmenServer omen, ServerPlayer viewer) {
		List<LivingEntity> seen = new ArrayList<>();

		for (ServerPlayer player : omen.server.getPlayerList().getPlayers()) {
			if (player != viewer && player.isAlive() && !player.isSpectator() && omen.identity.looksLikePlayer(viewer, player)) {
				seen.add(player);
			}
		}

		seen.addAll(omen.bots.bodies());
		seen.addAll(omen.decoys.mannequins());
		return seen;
	}
}
