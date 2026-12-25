package com.forsakenblank.omen.bot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** A player that nobody plays. It is in the world, but not in the player list, and nothing about it is saved. */
public final class Bot {
	private final ServerPlayer body;
	private final Life life;
	private final Keys keys;
	private final Walker walker;

	Bot(ServerPlayer body, Life life, Keys keys) {
		this.body = body;
		this.life = life;
		this.keys = keys;
		this.walker = new Walker(body, (forward, sneaking, sprinting) -> keys.press(forward, 0, sneaking, sprinting));
	}

	/** The keys that a player moves with. */
	@FunctionalInterface
	interface Keys {
		void press(float forward, float left, boolean sneaking, boolean sprinting);
	}

	/** What a bot does, and what happens to it. */
	public interface Life {
		void tick(Bot bot);

		/** It has no health left. It never really dies, so this has to heal it or remove it. */
		void outOfHealth(Bot bot, DamageSource source);

		/** Something else took it out of the world, such as {@code /kill}. It is gone already. */
		void gone(Bot bot);

		/** If it is in the player list. Call {@code omen.identity.changed()} when that is different now. */
		default boolean isListed() {
			return false;
		}

		/** If the world around it stays loaded, like for a player. Otherwise it has to take care of that itself. */
		default boolean loadsChunks() {
			return true;
		}
	}

	public ServerPlayer body() {
		return this.body;
	}

	/** The simple way to move it. Not together with {@link #steer}. */
	public Walker walker() {
		return this.walker;
	}

	/**
	 * Moves it like the keys of a player, seen from where it looks. It goes on like this until the next call.
	 *
	 * @param forward 1 for forward and -1 for back
	 * @param left    1 for left and -1 for right
	 */
	public void steer(float forward, float left, boolean sneaking, boolean sprinting) {
		this.keys.press(forward, left, sneaking, sprinting);
	}

	Life life() {
		return this.life;
	}
}
