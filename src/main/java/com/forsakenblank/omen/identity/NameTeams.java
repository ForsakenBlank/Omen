package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.mixin.identity.SetPlayerTeamInvoker;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

import org.jspecify.annotations.Nullable;

/**
 * Minecraft can only hide and colour name tags with teams. So players whose name looks different are put in a team of
 * their own, that only exists in the games of the players who see them like that. It copies the look of their real team.
 */
final class NameTeams {
	private static final Scoreboard NOWHERE = new Scoreboard();

	private final OmenServer omen;
	private final IdentityService identity;
	/** By viewer, and by the player it is about. */
	private final Map<UUID, Map<UUID, Look>> told = new HashMap<>();

	NameTeams(OmenServer omen, IdentityService identity) {
		this.omen = omen;
		this.identity = identity;
	}

	/** @param member the name of the player as it is shown */
	private record Look(String team, String member, Component prefix, Component suffix, ChatFormatting colour, Team.Visibility nameTag, Team.CollisionRule collision) {
		private PlayerTeam build() {
			PlayerTeam team = new PlayerTeam(NOWHERE, this.team);
			team.setPlayerPrefix(this.prefix);
			team.setPlayerSuffix(this.suffix);
			team.setColor(this.colour);
			team.setNameTagVisibility(this.nameTag);
			team.setCollisionRule(this.collision);
			team.getPlayers().add(this.member);
			return team;
		}
	}

	void forget(UUID viewer) {
		this.told.remove(viewer);
	}

	/** Brings the teams in every game up to date with the faces. */
	void update(List<ServerPlayer> players) {
		Set<UUID> online = new HashSet<>();
		players.forEach(player -> online.add(player.getUUID()));
		this.told.keySet().retainAll(online);

		List<ServerPlayer> targets = new ArrayList<>(players);
		targets.addAll(this.omen.smoke.botsInside());

		for (ServerPlayer viewer : players) {
			Map<UUID, Look> wanted = new HashMap<>();

			for (ServerPlayer target : targets) {
				Look look = this.look(viewer, target);

				if (look != null) {
					wanted.put(target.getUUID(), look);
				}
			}

			this.update(viewer, wanted);
		}
	}

	private void update(ServerPlayer viewer, Map<UUID, Look> wanted) {
		Map<UUID, Look> now = this.told.getOrDefault(viewer.getUUID(), Map.of());

		if (now.equals(wanted)) {
			return;
		}

		Set<String> freed = new HashSet<>();
		now.forEach((id, look) -> {
			if (!look.equals(wanted.get(id))) {
				this.identity.send(viewer, ClientboundSetPlayerTeamPacket.createRemovePacket(look.build()));
				freed.add(look.member());
			}
		});
		wanted.forEach((id, look) -> {
			// Two players can have the same name. Then taking one out also took the other out.
			if (!look.equals(now.get(id)) || freed.contains(look.member())) {
				PlayerTeam team = look.build();
				this.identity.send(viewer, look.equals(now.get(id))
					? ClientboundSetPlayerTeamPacket.createPlayerPacket(team, look.member(), ClientboundSetPlayerTeamPacket.Action.ADD)
					: ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true));
				freed.remove(look.member());
			}
		});

		for (String member : freed) {
			PlayerTeam real = this.omen.server.getScoreboard().getPlayersTeam(member);

			if (real != null) {
				this.identity.send(viewer, ClientboundSetPlayerTeamPacket.createPlayerPacket(real, member, ClientboundSetPlayerTeamPacket.Action.ADD));
			}
		}

		if (wanted.isEmpty()) {
			this.told.remove(viewer.getUUID());
		} else {
			this.told.put(viewer.getUUID(), wanted);
		}
	}

	/** The team this player needs in the game of the viewer, or null when their real one is fine. */
	private @Nullable Look look(ServerPlayer viewer, ServerPlayer target) {
		Face face = this.identity.face(viewer, target);

		if (face.hidden()) {
			return null;
		}

		Persona persona = face.persona();
		// By their lives or their Omen team.
		ChatFormatting colour = this.identity.colour(target.getUUID(), persona);
		Component tag = this.identity.teamTag(target.getUUID(), persona);
		boolean plain = colour == null && tag == null;

		// Without a colour, only other people need a made up team, and only for names that differ.
		if (plain && (viewer == target || face.mob() != null && persona == null)) {
			return null;
		}

		String name = persona == null ? target.getScoreboardName() : persona.name();
		// Who passes for someone else also passes for a member of their team.
		PlayerTeam real = persona != null && persona.borrowed() ? this.omen.server.getScoreboard().getPlayersTeam(name) : target.getTeam();
		boolean lostTeam = persona != null && !persona.borrowed() && real != null;

		boolean nameTag = face.nameTag() && !this.omen.smoke.hidesName(viewer, target);

		if (nameTag && !lostTeam && plain) {
			return null;
		}

		PlayerTeam base = real == null ? new PlayerTeam(NOWHERE, "") : real;
		EventTeam side = this.identity.team(target.getUUID(), persona);
		// The list is sorted by team first, so this keeps everyone where they were, and members of an Omen team next to each other.
		String team = base.getName() + " omen " + (side == null ? "" : side.id()) + " " + name.toLowerCase(Locale.ROOT) + " " + target.getId();
		Component prefix = tag == null ? base.getPlayerPrefix() : Component.empty().append(tag).append(base.getPlayerPrefix());
		return new Look(team, name, prefix, base.getPlayerSuffix(), colour == null ? base.getColor() : colour,
			nameTag ? nameTag(base, viewer) : Team.Visibility.NEVER, base.getCollisionRule());
	}

	/** The viewer is never in the made up team, so what depends on that is worked out here. */
	private static Team.Visibility nameTag(PlayerTeam team, ServerPlayer viewer) {
		boolean own = team.isAlliedTo(viewer.getTeam());
		return switch (team.getNameTagVisibility()) {
			case ALWAYS -> Team.Visibility.ALWAYS;
			case NEVER -> Team.Visibility.NEVER;
			case HIDE_FOR_OTHER_TEAMS -> own ? Team.Visibility.ALWAYS : Team.Visibility.NEVER;
			case HIDE_FOR_OWN_TEAM -> own ? Team.Visibility.NEVER : Team.Visibility.ALWAYS;
		};
	}

	/**
	 * Something about a real team is sent to a player. Names that are in a made up team in their game are left out, because
	 * a game that is told to take someone out of a team they are not in disconnects. Gives null when nothing changes.
	 */
	@Nullable List<Packet<?>> filter(ServerPlayer viewer, ClientboundSetPlayerTeamPacket packet) {
		// The look of a team can have changed as well.
		this.identity.changed();
		Map<UUID, Look> now = this.told.get(viewer.getUUID());

		if (now == null || packet.getPlayers().isEmpty()) {
			return null;
		}

		Collection<String> made = now.values().stream().map(Look::member).toList();
		List<String> kept = packet.getPlayers().stream().filter(name -> !made.contains(name)).toList();

		if (kept.size() == packet.getPlayers().size()) {
			return null;
		}

		if (kept.isEmpty() && packet.getTeamAction() == null) {
			return List.of();
		}

		return List.of(SetPlayerTeamInvoker.omen$create(packet.getName(), ((SetPlayerTeamInvoker) packet).omen$getMethod(), packet.getParameters(), kept));
	}
}
