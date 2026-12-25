package com.forsakenblank.omen.core;

import com.forsakenblank.omen.mixin.CommandSourceStackAccessor;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.rcon.RconConsoleSource;

import org.jspecify.annotations.Nullable;

/** Who is doing something: a player, or the server console. */
public final class Actor {
	/** For what Omen does by itself, such as opening a dimension on its date. May do the same as the console. */
	public static final Actor OMEN = new Actor(null, "Omen");

	private final @Nullable ServerPlayer player;
	private final String name;

	private Actor(@Nullable ServerPlayer player, String name) {
		this.player = player;
		this.name = name;
	}

	public static Actor of(ServerPlayer player) {
		return new Actor(player, player.getGameProfile().name());
	}

	/**
	 * Finds who really sent a command. {@code /execute as} only changes the entity, so an operator could otherwise act as
	 * the owner. Command blocks, signs and functions are nobody, and get null.
	 */
	public static @Nullable Actor of(CommandSourceStack stack) {
		MinecraftServer server = stack.getServer();

		if (server == null) {
			return null;
		}

		CommandSource source = ((CommandSourceStackAccessor) stack).omen$getSource();

		if (source == server || source instanceof RconConsoleSource) {
			return Commands.LEVEL_OWNERS.check(stack.permissions()) ? new Actor(null, "Console") : null;
		}

		if (stack.getEntity() instanceof ServerPlayer player && player.commandSource() == source) {
			return of(player);
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.commandSource() == source) {
				return of(player);
			}
		}

		return null;
	}

	public boolean isConsole() {
		return this.player == null;
	}

	public @Nullable ServerPlayer player() {
		return this.player;
	}

	public @Nullable UUID id() {
		return this.player == null ? null : this.player.getUUID();
	}

	/** Only for actors that are not the console. */
	public UUID requireId() {
		return Objects.requireNonNull(this.player).getUUID();
	}

	public String name() {
		return this.name;
	}

	public boolean is(UUID other) {
		return other.equals(this.id());
	}

	/** The player behind this actor, or a clear refusal when the console did it. */
	public ServerPlayer requirePlayer() throws RefusedException {
		if (this.player == null) {
			throw new RefusedException(Text.tr("command.player_only", "Only a player can do this. From the console, use the form of the command that names a player."));
		}

		return this.player;
	}
}
