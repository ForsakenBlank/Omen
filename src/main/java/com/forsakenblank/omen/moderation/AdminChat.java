package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * MOD-06: a chat for everyone who has the permission for it. Its messages never go through Minecraft's chat, so nothing
 * that listens there hears them.
 */
public final class AdminChat {
	private static final int MAX_KEPT = 100;

	private final OmenServer omen;
	/** Whose normal chat goes here. */
	private final Set<UUID> talking = new HashSet<>();
	/** Newest first, until the server stops. */
	private final Deque<Line> lines = new ArrayDeque<>();

	/** @param writer null for the server console */
	public record Line(long time, @Nullable UUID writer, String name, String text) {
	}

	public AdminChat(OmenServer omen) {
		this.omen = omen;
	}

	/** Call this while the game starts, after {@link Punishments#register}, so that muted players cannot write here either. */
	public static void register() {
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, chat) -> {
			OmenServer omen = OmenServer.get();

			if (omen == null || !omen.adminChat.isTalking(sender)) {
				return true;
			}

			try {
				omen.adminChat.say(Actor.of(sender), message.signedContent());
			} catch (RefusedException e) {
				sender.sendSystemMessage(Text.bad(e.reason()));
			}

			return false;
		});
	}

	/** If what this player writes in chat goes to the admin chat. */
	public boolean isTalking(ServerPlayer player) {
		if (!this.talking.contains(player.getUUID())) {
			return false;
		}

		if (this.canUse(player)) {
			return true;
		}

		this.talking.remove(player.getUUID());
		player.sendSystemMessage(Text.bad(Text.tr("adminchat.lost", "You no longer have access to the admin chat. Your messages go to everyone again.")));
		return true;
	}

	private boolean canUse(ServerPlayer player) {
		return this.omen.permissions.allowed(Actor.of(player), AdminTool.ADMIN_CHAT.node());
	}

	/** Gives true when their normal chat goes here from now on. */
	public boolean toggle(ServerPlayer player) throws RefusedException {
		this.omen.permissions.require(Actor.of(player), AdminTool.ADMIN_CHAT);
		boolean now = this.talking.add(player.getUUID());

		if (!now) {
			this.talking.remove(player.getUUID());
		}

		this.omen.views.changed();
		return now;
	}

	public void say(Actor actor, String text) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.ADMIN_CHAT);
		ServerPlayer writer = actor.player();

		if (writer != null && this.omen.punishments.isMuted(writer.getUUID())) {
			throw new RefusedException(this.omen.punishments.muteMessage(writer.getUUID()));
		}

		if (text.isBlank()) {
			throw new RefusedException(Text.tr("adminchat.empty", "Type what you want to say."));
		}

		this.lines.addFirst(new Line(System.currentTimeMillis(), actor.id(), actor.name(), text));

		if (this.lines.size() > MAX_KEPT) {
			this.lines.removeLast();
		}

		// The name of a player can look different for everyone who reads it.
		Component name = writer == null ? Component.literal(actor.name()) : writer.getDisplayName();
		Component message = Component.empty()
			.append(Text.tr("adminchat.prefix", "[Admin chat]").withStyle(ChatFormatting.LIGHT_PURPLE))
			.append(" ").append(name).append(": " + text);
		boolean missed = false;

		for (ServerPlayer reader : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
			if (!this.canUse(reader)) {
				continue;
			}

			if (writer == null || this.omen.dead.mayRead(reader, writer)) {
				reader.sendSystemMessage(message);
			} else {
				missed = true;
			}
		}

		this.omen.server.sendSystemMessage(message);

		if (missed) {
			writer.sendSystemMessage(Text.muted(Text.tr("adminchat.apart", "Admins who still have lives did not get this, because the server keeps the chat of players without lives apart.")));
		}

		this.omen.views.changed();
	}

	/** What was said, newest first. */
	public List<Line> lines() {
		return List.copyOf(this.lines);
	}

	public void left(UUID player) {
		this.talking.remove(player);
	}
}
