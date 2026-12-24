package com.forsakenblank.omen.net;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.Quiet;

import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * Runs commands from the Omen console. The answers are sent between two markers, so that the player's game shows them in
 * the console instead of in chat.
 */
public final class ConsoleService {
	private final OmenServer omen;
	/** Whose console command is running right now. */
	private @Nullable UUID running;

	public ConsoleService(OmenServer omen) {
		this.omen = omen;
	}

	/** Does the same as typing it in chat, with the same checks. */
	void run(ServerPlayer player, String command) {
		player.resetLastActionTime();
		this.answer(player, () -> Quiet.asNobody(() -> this.omen.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command)));
	}

	/** For commands that answer later, such as after reading a file. The answer goes to where the command came from. */
	public Runnable later(Runnable answer) {
		UUID id = this.running;

		if (id == null) {
			return answer;
		}

		return () -> {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (player != null) {
				this.answer(player, answer);
			}
		};
	}

	void answer(ServerPlayer player, Runnable action) {
		UUID before = this.running;
		this.running = player.getUUID();
		ServerPlayNetworking.send(player, new ConsolePayload(true));

		try {
			action.run();
		} finally {
			this.running = before;
			ServerPlayNetworking.send(player, new ConsolePayload(false));
		}
	}
}
