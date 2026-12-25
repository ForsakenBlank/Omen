package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.permission.Levels;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A chat for the members of a team. Like the admin chat, its messages never go through the chat of Minecraft. */
public final class TeamChat {
	private final OmenServer omen;
	/** Whose normal chat goes to their team. */
	private final Set<UUID> talking = new HashSet<>();

	public TeamChat(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts, after the punishments and the admin chat, which come first. */
	public static void register() {
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, chat) -> {
			OmenServer omen = OmenServer.get();

			if (omen == null || !omen.teamChat.isTalking(sender)) {
				return true;
			}

			try {
				omen.teamChat.say(sender, message.signedContent());
			} catch (RefusedException e) {
				sender.sendSystemMessage(Text.bad(e.reason()));
			}

			return false;
		});
	}

	/** If this message is for the team. When they lost their team, {@link #say} refuses it, and only the next one goes to everyone. */
	private boolean isTalking(ServerPlayer player) {
		if (!this.talking.contains(player.getUUID())) {
			return false;
		}

		if (this.omen.teams.of(player.getUUID()) == null || !this.canUse(player)) {
			this.talking.remove(player.getUUID());
		}

		return true;
	}

	private boolean canUse(ServerPlayer player) {
		return this.omen.permissions.levels(player.getUUID(), Features.TEAM_CHAT) != Levels.NONE;
	}

	/** Gives true when their normal chat goes to the team from now on. */
	boolean toggle(ServerPlayer player) throws RefusedException {
		this.requireTeam(player);
		boolean now = this.talking.add(player.getUUID());

		if (!now) {
			this.talking.remove(player.getUUID());
		}

		return now;
	}

	private EventTeam requireTeam(ServerPlayer player) throws RefusedException {
		EventTeam team = this.omen.teams.of(player.getUUID());

		if (team == null) {
			throw new RefusedException(Text.tr("team.none", "You are not in a team."));
		}

		return team;
	}

	void say(ServerPlayer writer, String text) throws RefusedException {
		EventTeam team = this.requireTeam(writer);

		if (!this.canUse(writer)) {
			throw new RefusedException(Text.tr("feature.denied", "You do not have access to %s.", Features.TEAM_CHAT.name()));
		}

		if (this.omen.punishments.isMuted(writer.getUUID())) {
			throw new RefusedException(this.omen.punishments.muteMessage(writer.getUUID()));
		}

		if (text.isBlank()) {
			throw new RefusedException(Text.tr("adminchat.empty", "Type what you want to say."));
		}

		Component message = Component.empty()
			.append(Text.tr("teamchat.prefix", "[Team chat]").withStyle(team.colour().formatting()))
			.append(" ").append(writer.getDisplayName()).append(": " + text);
		boolean missed = false;

		for (ServerPlayer reader : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
			if (!team.members.containsKey(reader.getUUID()) && !this.omen.messages.hearsAll(reader)) {
				continue;
			}

			if (this.omen.dead.mayRead(reader, writer)) {
				reader.sendSystemMessage(message);
			} else {
				missed = true;
			}
		}

		this.omen.server.sendSystemMessage(message);

		if (missed) {
			writer.sendSystemMessage(Text.muted(Text.tr("teamchat.apart", "Members who still have lives did not get this, because the server keeps the chat of players without lives apart.")));
		}
	}

	public void left(UUID player) {
		this.talking.remove(player);
	}
}
