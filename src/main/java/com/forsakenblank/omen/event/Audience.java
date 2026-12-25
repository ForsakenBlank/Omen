package com.forsakenblank.omen.event;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.arena.Arena;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.permission.Role;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who something is for: everyone, a team, a role, whoever is in an arena, or one player. Typed as {@code all},
 * {@code team.red}, {@code role.vip}, {@code arena.main} or the name of a player. It is looked at again every time, so
 * players who join a team later count too.
 *
 * @param id the ID of the team, role or arena, or the UUID of the player
 */
public record Audience(Kind kind, String id, String name) {
	public static final String ALL = "all";
	public static final Audience EVERYONE = new Audience(Kind.ALL, "", "");
	private static final String TEAM = "team.";
	private static final String ROLE = "role.";
	private static final String ARENA = "arena.";

	public enum Kind {
		ALL,
		TEAM,
		ROLE,
		ARENA,
		PLAYER
	}

	public static Audience parse(OmenServer omen, String text) throws RefusedException {
		String typed = text.trim();
		String lower = typed.toLowerCase(Locale.ROOT);

		if (lower.equals(ALL)) {
			return EVERYONE;
		}

		if (lower.startsWith(TEAM)) {
			EventTeam team = omen.teams.require(lower.substring(TEAM.length()));
			return new Audience(Kind.TEAM, team.id(), team.name());
		}

		if (lower.startsWith(ROLE)) {
			Role role = omen.roles.require(lower.substring(ROLE.length()));
			return new Audience(Kind.ROLE, role.id(), role.name());
		}

		if (lower.startsWith(ARENA)) {
			Arena arena = omen.arenas.require(lower.substring(ARENA.length()));
			return new Audience(Kind.ARENA, arena.id(), arena.name());
		}

		var player = omen.players.find(typed);
		return new Audience(Kind.PLAYER, player.id().toString(), player.name());
	}

	/** The same text that {@link #parse} reads. */
	public String text() {
		return switch (this.kind) {
			case ALL -> ALL;
			case TEAM -> TEAM + this.id;
			case ROLE -> ROLE + this.id;
			case ARENA -> ARENA + this.id;
			case PLAYER -> this.id;
		};
	}

	/** Everything that can be typed, apart from players. */
	public static Stream<Audience> groups(OmenServer omen) {
		return Stream.of(
			Stream.of(EVERYONE),
			omen.teams.all().stream().map(team -> new Audience(Kind.TEAM, team.id(), team.name())),
			omen.roles.all().stream().filter(role -> !role.isDefault()).map(role -> new Audience(Kind.ROLE, role.id(), role.name())),
			omen.arenas.all().stream().map(arena -> new Audience(Kind.ARENA, arena.id(), arena.name()))).flatMap(all -> all);
	}

	public boolean has(OmenServer omen, ServerPlayer player) {
		UUID id = player.getUUID();
		return switch (this.kind) {
			case ALL -> true;
			case TEAM -> {
				EventTeam team = omen.teams.of(id);
				yield team != null && team.id().equals(this.id);
			}
			case ROLE -> omen.roles.of(id).stream().anyMatch(role -> role.id().equals(this.id));
			case ARENA -> {
				Arena arena = omen.arenas.get(this.id);
				// Whoever watches someone in there is not in there.
				yield arena != null && !SpectateService.isWatching(player) && arena.contains(player.level(), player.position());
			}
			case PLAYER -> id.toString().equals(this.id);
		};
	}

	/** Everyone it is for who is online now. */
	public List<ServerPlayer> players(OmenServer omen) {
		return omen.server.getPlayerList().getPlayers().stream().filter(player -> this.has(omen, player)).toList();
	}

	public Component describe() {
		return switch (this.kind) {
			case ALL -> Text.tr("audience.all", "Everyone");
			case TEAM -> Text.tr("audience.team", "Team %s", this.name);
			case ROLE -> Text.tr("audience.role", "Role %s", this.name);
			case ARENA -> Text.tr("audience.arena", "In the arena %s", this.name);
			case PLAYER -> Text.plain(this.name);
		};
	}
}
