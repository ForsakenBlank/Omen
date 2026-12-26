package com.forsakenblank.omen.combat;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.dummy.Dummy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** The last player that each player hit. Test dummies count, and other bots do not. */
public final class LastHits {
	private static final int MILLISECONDS_PER_TICK = 50;

	private final OmenServer omen;
	private final Map<UUID, Hit> hits = new HashMap<>();

	/** @param at the tick of the scheduler */
	public record Hit(UUID victim, long at) {
	}

	public LastHits(OmenServer omen) {
		this.omen = omen;
	}

	public void note(ServerPlayer attacker, ServerPlayer victim) {
		if (!BotService.isBot(victim) || BotService.life(victim) instanceof Dummy) {
			this.hits.put(attacker.getUUID(), new Hit(victim.getUUID(), this.omen.scheduler.now()));
		}
	}

	/** The last hit, when it is not longer ago than this many milliseconds. */
	public @Nullable Hit of(UUID attacker, long within) {
		Hit hit = this.hits.get(attacker);
		return hit == null || (this.omen.scheduler.now() - hit.at) * MILLISECONDS_PER_TICK > within ? null : hit;
	}
}
