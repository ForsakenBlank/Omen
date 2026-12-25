package com.forsakenblank.omen.messages;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.permission.Role;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Decides what death, join, leave, advancement and chat messages look like, and who gets them. */
public final class Messages {
	private static final int BLOCKS_PER_CHUNK = 16;

	private final OmenServer omen;

	/** How close someone is to what a message is about. */
	private enum Distance {
		NEAR,
		FAR,
		GONE
	}

	public Messages(OmenServer omen) {
		this.omen = omen;
	}

	/** If death messages still go out like Minecraft does it. */
	public boolean changesDeath(ServerPlayer victim) {
		return this.omen.settings.get(MessageSettings.DEATH_MODE, victim.getUUID()) != MessageMode.SHOWN || this.ranged();
	}

	public boolean ranged() {
		return this.omen.settings.get(MessageSettings.CHAT_RANGE) > 0;
	}

	/** @param audience who Minecraft would send it to */
	public void death(ServerPlayer victim, Component message, Predicate<ServerPlayer> audience) {
		MessageMode mode = this.omen.settings.get(MessageSettings.DEATH_MODE, victim.getUUID());
		// The console always gets the real one.
		this.omen.server.sendSystemMessage(message);

		if (mode == MessageMode.HIDDEN) {
			return;
		}

		Component shown = switch (mode) {
			case EDITED -> this.deathText(victim);
			case DISGUISED -> this.omen.identity.scrambled(message);
			default -> message;
		};
		Component far = Component.literal(this.omen.settings.get(MessageSettings.FAR_DEATH_TEXT)).withStyle(ChatFormatting.GRAY);

		for (ServerPlayer reader : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
			if (!audience.test(reader)) {
				continue;
			}

			switch (this.distance(reader, victim)) {
				case NEAR -> reader.sendSystemMessage(shown);
				case FAR -> reader.sendSystemMessage(far);
				case GONE -> {
				}
			}
		}
	}

	private Component deathText(ServerPlayer victim) {
		LivingEntity killer = victim.getKillCredit();
		Component who = killer == null || killer == victim ? Component.literal("something") : killer.getDisplayName();
		// The key starts with "death.", so that names in it are treated like in a death message of Minecraft.
		return Component.translatableWithFallback("death.omen.edited", template(this.omen.settings.get(MessageSettings.DEATH_TEXT, victim.getUUID())),
			victim.getDisplayName(), who);
	}

	/** Join and leave. */
	public void arrival(ServerPlayer player, Component original, boolean leaving) {
		MessageMode mode = this.omen.settings.get(MessageSettings.JOIN_MODE, player.getUUID());

		if (mode == MessageMode.SHOWN) {
			this.omen.server.getPlayerList().broadcastSystemMessage(original, false);
			return;
		}

		this.omen.server.sendSystemMessage(original);

		if (mode == MessageMode.HIDDEN) {
			return;
		}

		MutableComponent shown;

		if (mode == MessageMode.EDITED) {
			String text = this.omen.settings.get(leaving ? MessageSettings.LEAVE_TEXT : MessageSettings.JOIN_TEXT, player.getUUID());
			shown = Component.translatableWithFallback("chat.omen.arrival", template(text), player.getDisplayName()).withStyle(ChatFormatting.YELLOW);
		} else {
			shown = this.omen.identity.scrambled(original).copy();
		}

		for (ServerPlayer reader : this.omen.server.getPlayerList().getPlayers()) {
			// Changed messages are not recognised as being about them anymore, so it is checked here.
			if (reader == player || !this.omen.identity.face(reader, player).hidden()) {
				reader.sendSystemMessage(shown);
			}
		}
	}

	/** Join and leave of someone who only looks like a player, such as a null member. */
	public void arrivalOf(String name, boolean leaving) {
		Component shown = Component.literal(name);

		if (this.omen.settings.get(MessageSettings.JOIN_MODE) == MessageMode.EDITED) {
			String text = this.omen.settings.get(leaving ? MessageSettings.LEAVE_TEXT : MessageSettings.JOIN_TEXT);
			this.crowd(Component.translatableWithFallback("chat.omen.arrival", template(text), shown).withStyle(ChatFormatting.YELLOW));
		} else {
			this.crowd(Component.translatable(leaving ? "multiplayer.player.left" : "multiplayer.player.joined", shown).withStyle(ChatFormatting.YELLOW));
		}
	}

	/** One message about many of them at once. Is hidden together with the ones about players. */
	public void crowd(Component message) {
		if (this.omen.settings.get(MessageSettings.JOIN_MODE) == MessageMode.HIDDEN) {
			this.omen.server.sendSystemMessage(message);
		} else {
			this.omen.server.getPlayerList().broadcastSystemMessage(message, false);
		}
	}

	public void advancement(ServerPlayer player, Component message) {
		if (this.omen.settings.get(MessageSettings.HIDE_ADVANCEMENTS, player.getUUID())) {
			this.omen.server.sendSystemMessage(message);
		} else {
			this.omen.server.getPlayerList().broadcastSystemMessage(message, false);
		}
	}

	/**
	 * Whether a chat message of a player reaches someone. When they are too far for it but close enough for the short text,
	 * they get that right here.
	 */
	public boolean chatReaches(ServerPlayer reader, ServerPlayer writer) {
		if (!this.ranged()) {
			return true;
		}

		Distance distance = this.distance(reader, writer);

		if (distance == Distance.FAR) {
			reader.sendSystemMessage(Component.literal(this.omen.settings.get(MessageSettings.FAR_CHAT_TEXT)).withStyle(ChatFormatting.GRAY));
		}

		return distance == Distance.NEAR;
	}

	private Distance distance(ServerPlayer reader, ServerPlayer about) {
		int near = this.omen.settings.get(MessageSettings.CHAT_RANGE);

		if (near == 0 || reader == about || this.hearsAll(reader)) {
			return Distance.NEAR;
		}

		if (reader.level() != about.level()) {
			return Distance.GONE;
		}

		double blocks = Math.sqrt(reader.distanceToSqr(about));

		if (blocks <= near * BLOCKS_PER_CHUNK) {
			return Distance.NEAR;
		}

		return blocks <= this.omen.settings.get(MessageSettings.FAR_RANGE) * BLOCKS_PER_CHUNK ? Distance.FAR : Distance.GONE;
	}

	/** If someone gets every message, whoever it is kept from. */
	public boolean hearsAll(ServerPlayer reader) {
		List<String> roles = this.omen.settings.get(MessageSettings.HEAR_ALL);
		return !roles.isEmpty() && this.omen.roles.of(reader.getUUID()).stream().map(Role::id).anyMatch(id -> roles.stream().anyMatch(id::equalsIgnoreCase));
	}

	/** Turns a typed text with {player} and {killer} into a text with arguments. */
	private static String template(String typed) {
		return typed.replace("%", "%%").replace("{player}", "%1$s").replace("{killer}", "%2$s");
	}
}
