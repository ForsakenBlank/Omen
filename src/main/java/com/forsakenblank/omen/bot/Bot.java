package com.forsakenblank.omen.bot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** A player that nobody plays. It is in the world, but not in the player list, and nothing about it is saved. */
public final class Bot {
	private final ServerPlayer body;
	private final Life life;
	private final Walker walker;

	Bot(ServerPlayer body, Life life, Walker walker) {
		this.body = body;
		this.life = life;
		this.walker = walker;
	}

	/** What a bot does, and what happens to it. */
	public interface Life {
		void tick(Bot bot);

		/** It has no health left. It never really dies, so this has to heal it or remove it. */
		void outOfHealth(Bot bot, DamageSource source);

		/** Something else took it out of the world, such as {@code /kill}. It is gone already. */
		void gone(Bot bot);
	}

	public ServerPlayer body() {
		return this.body;
	}

	public Walker walker() {
		return this.walker;
	}

	Life life() {
		return this.life;
	}
}
