package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.mixin.identity.PlayerInfoUpdateAccessor;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.PlayerTeam;

import org.jspecify.annotations.Nullable;

/** Makes entries for the player list. Every player a game can show needs one, also when it is not in the list. */
final class TabEntries {
	/** What can change about an entry later on, and tells nothing about who it is. */
	private static final EnumSet<Action> UPDATES = EnumSet.of(Action.UPDATE_GAME_MODE, Action.UPDATE_LATENCY, Action.UPDATE_HAT, Action.UPDATE_LIST_ORDER);
	/** How many default skins Minecraft has, and the one that every anonymous entry gets. */
	private static final int DEFAULT_SKINS = 18;
	private static final int STEVE = 6;

	private TabEntries() {
	}

	static ClientboundPlayerInfoUpdatePacket packet(EnumSet<Action> actions, List<Entry> entries) {
		ClientboundPlayerInfoUpdatePacket packet = new ClientboundPlayerInfoUpdatePacket(actions, List.of());
		((PlayerInfoUpdateAccessor) packet).omen$setEntries(entries);
		return packet;
	}

	/** The entries that are in the list for this face. */
	static List<Packet<?>> listed(ServerPlayer target, Face face, UUID anonymous) {
		if (face.hidden()) {
			return List.of();
		}

		return switch (face.listing()) {
			case SHOWN -> List.of(face.persona() == null ? real(target) : entry(target, face.persona().profile(), true));
			case ANONYMOUS -> List.of(packet(EnumSet.allOf(Action.class),
				List.of(new Entry(anonymous, new GameProfile(anonymous, NameSettings.ANONYMOUS_NAME), true, 0, GameType.DEFAULT_MODE, null, true, 0, null))));
			case OFF -> List.of();
		};
	}

	/** Minecraft's own entry. */
	private static Packet<?> real(ServerPlayer target) {
		ClientboundPlayerInfoUpdatePacket packet = ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(target));
		return PossessService.isInside(target) ? packet(packet.actions(), packet.entries().stream().map(entry -> withShownMode(entry, target)).toList()) : packet;
	}

	/** The list shows who is a spectator. Whoever is inside of a mob is one, and nobody may find that out. */
	private static GameType shownMode(ServerPlayer target) {
		OmenServer omen = PossessService.isInside(target) ? OmenServer.get() : null;
		return omen == null ? target.gameMode() : omen.spectate.modeOf(target);
	}

	/** Gives the same entry when nothing has to change. */
	static Entry withShownMode(Entry entry, ServerPlayer target) {
		GameType mode = PossessService.isInside(target) ? shownMode(target) : entry.gameMode();
		return mode == entry.gameMode() ? entry
			: new Entry(entry.profileId(), entry.profile(), entry.listed(), entry.latency(), mode, entry.displayName(), entry.showHat(), entry.listOrder(), entry.chatSession());
	}

	/** The IDs of the entries that {@link #listed} makes. */
	static List<UUID> listedIds(UUID target, Face face, UUID anonymous) {
		if (face.hidden()) {
			return List.of();
		}

		return switch (face.listing()) {
			case SHOWN -> List.of(entityId(target, face));
			case ANONYMOUS -> List.of(anonymous);
			case OFF -> List.of();
		};
	}

	/** The ID of the player themselves, which their body and their entry have in common. */
	static UUID entityId(UUID target, Face face) {
		return face.persona() == null ? target : face.persona().id();
	}

	/** The entry for someone who is near but not in the list. */
	static Packet<?> near(ServerPlayer target, Face face) {
		return entry(target, face.persona() == null ? target.getGameProfile() : face.persona().profile(), false);
	}

	/** Leaves out the key that signs chat messages, because that belongs to the real account. */
	private static Packet<?> entry(ServerPlayer target, GameProfile profile, boolean listed) {
		return packet(EnumSet.allOf(Action.class), List.of(new Entry(
			profile.id(),
			profile,
			listed,
			target.connection.latency(),
			shownMode(target),
			null,
			target.isModelPartShown(PlayerModelPart.HAT),
			target.getTabListOrder(),
			null)));
	}

	/** Puts a note behind the name in the list, or takes it away. */
	static Packet<?> note(ServerPlayer target, @Nullable Component note, @Nullable ChatFormatting colour, @Nullable Component tag) {
		Component name = target.getTabListDisplayName();

		if (note != null) {
			MutableComponent own = PlayerTeam.formatNameForTeam(target.getTeam(), target.getName());
			name = Component.empty().append(tag == null ? Component.empty() : tag).append(colour == null ? own : own.withStyle(colour)).append(note);
		}
		return packet(EnumSet.of(Action.UPDATE_DISPLAY_NAME), List.of(new Entry(
			target.getUUID(), null, true, target.connection.latency(), target.gameMode(), name, true, 0, null)));
	}

	/** Passes a change of the real entry on to another one. */
	static List<Packet<?>> updated(Entry change, EnumSet<Action> actions, UUID entry) {
		EnumSet<Action> passed = EnumSet.copyOf(actions);
		passed.retainAll(UPDATES);

		if (passed.isEmpty()) {
			return List.of();
		}

		return List.of(packet(passed, List.of(new Entry(entry, null, change.listed(), change.latency(), change.gameMode(), null, change.showHat(), change.listOrder(), null))));
	}

	/** An ID that gives the same default skin every time, so that nobody can be recognised by it. */
	static UUID anonymousId() {
		UUID id;

		do {
			id = UUID.randomUUID();
		} while (Math.floorMod(id.hashCode(), DEFAULT_SKINS) != STEVE);

		return id;
	}
}
