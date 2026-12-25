package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.Role;

import java.util.List;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Keeps players without lives from giving things away. Everyone else is free from all of this. */
public final class DeadRules {
	private final OmenServer omen;

	public DeadRules(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, chat) -> {
			OmenServer omen = OmenServer.get();

			if (omen != null && omen.dead.speaksApart(sender)) {
				sender.displayClientMessage(Text.tr("dead.chat_apart", "Only players without lives can read your chat."), true);
			}
		});
	}

	/** If living players do not get what this player says. */
	private boolean speaksApart(ServerPlayer writer) {
		return this.omen.lives.isOut(writer.getUUID()) && this.omen.settings.get(DeadSettings.CHAT_APART, writer.getUUID());
	}

	/** If a message from one player may reach another one. */
	public boolean mayRead(ServerPlayer reader, ServerPlayer writer) {
		return reader == writer || !this.speaksApart(writer) || this.omen.lives.isOut(reader.getUUID()) || this.omen.messages.hearsAll(reader);
	}

	/** The same for a private message. Tells the writer when it does not arrive. */
	public boolean mayWhisper(ServerPlayer reader, ServerPlayer writer) {
		if (this.mayRead(reader, writer)) {
			return true;
		}

		writer.sendSystemMessage(Text.bad(Text.tr("dead.not_delivered", "%s still has lives, so your message did not reach them.", reader.getDisplayName())));
		return false;
	}

	/** If the rules let someone watch this player. Always true for someone who has lives. */
	public boolean allows(ServerPlayer viewer, ServerPlayer target) {
		if (!this.omen.lives.isOut(viewer.getUUID())) {
			return true;
		}

		return switch (this.omen.settings.get(DeadSettings.WATCH_RULE, viewer.getUUID())) {
			case ANYONE -> true;
			case TEAM -> this.omen.teams.areTogether(viewer.getUUID(), target.getUUID());
			case ROLES -> this.hasChosenRole(viewer, target);
			case NOBODY -> false;
		};
	}

	private boolean hasChosenRole(ServerPlayer viewer, ServerPlayer target) {
		List<String> roles = this.omen.settings.get(DeadSettings.WATCH_ROLES, viewer.getUUID());
		return this.omen.roles.of(target.getUUID()).stream().map(Role::id).anyMatch(id -> roles.stream().anyMatch(id::equalsIgnoreCase));
	}

	/** If this is a spectator without lives who has to stay in their place. */
	public boolean isGrounded(ServerPlayer player) {
		return player.gameMode() == GameType.SPECTATOR && this.omen.lives.isOut(player.getUUID())
			&& !this.omen.settings.get(DeadSettings.FLY_AROUND, player.getUUID());
	}
}
