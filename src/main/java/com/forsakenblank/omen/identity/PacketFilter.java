package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.mixin.identity.EntityAccessor;
import com.forsakenblank.omen.mixin.identity.LivingEntityAccessor;
import com.forsakenblank.omen.mixin.identity.PlayerAccessor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import io.netty.buffer.Unpooled;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.item.ItemEntity;

import org.jspecify.annotations.Nullable;

/**
 * Looks at everything Minecraft sends to a player, and changes what does not fit how others look to them. Works for games
 * without Omen, and what a player should not know never leaves the server.
 *
 * <p>Every method gives null when a packet can be sent as it is, and an empty list when it must not be sent at all.
 */
final class PacketFilter {
	/** Events that mean the same for every living entity: dying, using a totem, and the puff of smoke. */
	private static final List<Byte> SHARED_EVENTS = List.of((byte) 3, (byte) 35, (byte) 60);
	private static final byte FULL_DEBUG_SCREEN = 23;
	private static final int ON_FIRE = 1;
	private static final int SPRINTING = 1 << 3;
	private static final int INVISIBLE = 1 << 5;
	private static final int GLOWING = 1 << 6;
	private static final int NOBODY = -1;

	private final IdentityService identity;

	PacketFilter(IdentityService identity) {
		this.identity = identity;
	}

	@Nullable List<Packet<?>> change(ServerPlayer viewer, Packet<?> packet) {
		switch (packet) {
			case ClientboundLoginPacket login -> {
				return this.login(viewer, login);
			}
			case ClientboundEntityEventPacket event when event.getEventId() == FULL_DEBUG_SCREEN -> {
				// Only the player themselves gets this one.
				return this.identity.hidesCoordinates(viewer) ? List.of() : null;
			}
			case ClientboundSetDisplayObjectivePacket display when this.identity.omen().board.replaces(viewer, display) -> {
				return List.of();
			}
			default -> {
			}
		}

		if (this.identity.isPlain(viewer)) {
			// Names in messages and teams still get life colours and their team.
			return this.identity.changesNames() ? this.coloured(viewer, packet) : null;
		}

		return switch (packet) {
			case ClientboundBundlePacket bundle -> this.bundle(viewer, bundle);
			case ClientboundAddEntityPacket add -> this.add(viewer, add);
			case ClientboundRemoveEntitiesPacket remove -> this.remove(viewer, remove);
			case ClientboundSetEntityDataPacket data -> this.data(viewer, data);
			case ClientboundSetEquipmentPacket equipment -> this.hidesBody(viewer, equipment.getEntity()) ? List.of() : null;
			case ClientboundUpdateAttributesPacket attributes -> this.attributes(viewer, attributes);
			case ClientboundEntityEventPacket event -> this.event(viewer, event);
			case ClientboundAnimatePacket animation -> this.animation(viewer, animation);
			case ClientboundDamageEventPacket damage -> this.damage(viewer, damage);
			case ClientboundTakeItemEntityPacket take -> this.take(viewer, take);
			case ClientboundSetPassengersPacket passengers -> this.passengers(viewer, passengers);
			case ClientboundSetEntityLinkPacket link -> this.isHidden(viewer, link.getDestId()) ? List.of() : null;
			case ClientboundSoundEntityPacket sound -> this.isHidden(viewer, sound.getId()) ? List.of() : null;
			case ClientboundBlockDestructionPacket cracks -> this.isHidden(viewer, cracks.getId()) ? List.of() : null;
			// Someone who is pushed by it has to know, or they would not move.
			case ClientboundExplodePacket explosion -> explosion.playerKnockback().isEmpty() && Quiet.hidesFrom(viewer, null) ? List.of() : null;
			case ClientboundPlayerInfoUpdatePacket info -> this.info(viewer, info);
			case ClientboundPlayerInfoRemovePacket info -> this.infoRemoved(viewer, info);
			case ClientboundSetPlayerTeamPacket team -> this.identity.teams.filter(viewer, team);
			case ClientboundSetScorePacket score -> this.score(viewer, score);
			case ClientboundResetScorePacket score -> this.scoreGone(viewer, score);
			case ClientboundCommandSuggestionsPacket suggestions -> this.suggestions(viewer, suggestions);
			case ClientboundSystemChatPacket chat -> this.identity.names.givesAway(viewer, chat.content()) ? List.of()
				: this.text(viewer, chat.content(), text -> new ClientboundSystemChatPacket(text, chat.overlay()));
			case ClientboundPlayerCombatKillPacket kill -> this.text(viewer, kill.message(), text -> new ClientboundPlayerCombatKillPacket(kill.playerId(), text));
			case ClientboundSetTitleTextPacket title -> this.text(viewer, title.text(), ClientboundSetTitleTextPacket::new);
			case ClientboundSetSubtitleTextPacket title -> this.text(viewer, title.text(), ClientboundSetSubtitleTextPacket::new);
			case ClientboundSetActionBarTextPacket bar -> this.text(viewer, bar.text(), ClientboundSetActionBarTextPacket::new);
			case ClientboundDisguisedChatPacket chat -> this.chat(viewer, chat);
			case ClientboundPlayerChatPacket chat -> this.signedChat(viewer, chat);
			default -> null;
		};
	}

	/** Only what has names in it. */
	private @Nullable List<Packet<?>> coloured(ServerPlayer viewer, Packet<?> packet) {
		return switch (packet) {
			case ClientboundBundlePacket bundle -> this.bundle(viewer, bundle);
			case ClientboundSetPlayerTeamPacket team -> this.identity.teams.filter(viewer, team);
			case ClientboundSystemChatPacket chat -> this.text(viewer, chat.content(), text -> new ClientboundSystemChatPacket(text, chat.overlay()));
			case ClientboundPlayerCombatKillPacket kill -> this.text(viewer, kill.message(), text -> new ClientboundPlayerCombatKillPacket(kill.playerId(), text));
			case ClientboundDisguisedChatPacket chat -> this.chat(viewer, chat);
			case ClientboundPlayerChatPacket chat -> this.signedChat(viewer, chat);
			default -> null;
		};
	}

	private @Nullable List<Packet<?>> login(ServerPlayer viewer, ClientboundLoginPacket login) {
		if (!this.identity.hidesCoordinates(viewer)) {
			return null;
		}

		this.identity.startWithoutCoordinates(viewer);
		return login.reducedDebugInfo() ? null : List.of(new ClientboundLoginPacket(login.playerId(), login.hardcore(), login.levels(), login.maxPlayers(),
			login.chunkRadius(), login.simulationDistance(), true, login.showDeathScreen(), login.doLimitedCrafting(), login.commonPlayerSpawnInfo(), login.enforcesSecureChat()));
	}

	@SuppressWarnings("unchecked")
	private @Nullable List<Packet<?>> bundle(ServerPlayer viewer, ClientboundBundlePacket bundle) {
		List<Packet<? super ClientGamePacketListener>> result = new ArrayList<>();
		boolean same = true;

		for (Packet<? super ClientGamePacketListener> part : bundle.subPackets()) {
			List<Packet<?>> changed = this.change(viewer, part);

			if (changed == null) {
				result.add(part);
			} else {
				same = false;
				changed.forEach(packet -> result.add((Packet<? super ClientGamePacketListener>) packet));
			}
		}

		if (same) {
			return null;
		}

		return result.isEmpty() ? List.of() : List.of(new ClientboundBundlePacket(result));
	}

	/** How the player with this entity ID looks. Real when it is something else, or the viewer. */
	private Face face(ServerPlayer viewer, int entityId) {
		UUID player = this.identity.player(viewer, entityId);
		return player == null ? Face.REAL : this.identity.face(viewer, player);
	}

	/** If the viewer may not know that this player, or something they shot, exists. */
	private boolean isHidden(ServerPlayer viewer, int entityId) {
		if (this.face(viewer, entityId).hidden()) {
			return true;
		}

		Entity entity = viewer.level().getEntity(entityId);
		return entity != null && !this.identity.mayTrack(viewer, entity);
	}

	private boolean hidesBody(ServerPlayer viewer, int entityId) {
		Face face = this.face(viewer, entityId);
		return face.hidden() || face.mob() != null || face.veiled();
	}

	// Bodies

	private @Nullable List<Packet<?>> add(ServerPlayer viewer, ClientboundAddEntityPacket add) {
		UUID id = this.identity.player(viewer, add.getId());

		if (id == null) {
			return null;
		}

		Face face = this.identity.face(viewer, id);
		MobShape mob = face.mob();
		ServerPlayer target = this.identity.online(id);

		if (face.hidden()) {
			return List.of();
		}

		if (mob != null) {
			List<Packet<?>> packets = new ArrayList<>();
			packets.add(new ClientboundAddEntityPacket(add.getId(), mob.id(), add.getX(), add.getY(), add.getZ(), add.getXRot(), add.getYRot(),
				mob.type(), 0, add.getMovement(), add.getYHeadRot()));

			if (!mob.data().isEmpty()) {
				packets.add(new ClientboundSetEntityDataPacket(add.getId(), mob.data()));
			}

			if (!mob.equipment().isEmpty() && !face.veiled()) {
				packets.add(new ClientboundSetEquipmentPacket(add.getId(), mob.equipment()));
			}

			return packets;
		}

		if (face.hasRealEntry() || target == null) {
			return null;
		}

		List<Packet<?>> packets = new ArrayList<>();
		UUID shown = TabEntries.entityId(id, face);

		if (face.hasNearEntry()) {
			packets.add(TabEntries.near(target, face));
			this.identity.near(viewer).put(add.getId(), shown);
		}

		packets.add(new ClientboundAddEntityPacket(add.getId(), shown, add.getX(), add.getY(), add.getZ(), add.getXRot(), add.getYRot(),
			add.getType(), add.getData(), add.getMovement(), add.getYHeadRot()));
		return packets;
	}

	private @Nullable List<Packet<?>> remove(ServerPlayer viewer, ClientboundRemoveEntitiesPacket remove) {
		List<UUID> entries = new ArrayList<>();

		for (int id : remove.getEntityIds()) {
			UUID entry = this.identity.near(viewer).remove(id);

			if (entry != null) {
				entries.add(entry);
			}
		}

		return entries.isEmpty() ? null : List.of(remove, new ClientboundPlayerInfoRemovePacket(entries));
	}

	private @Nullable List<Packet<?>> data(ServerPlayer viewer, ClientboundSetEntityDataPacket packet) {
		UUID id = this.identity.player(viewer, packet.id());

		if (id == null) {
			return null;
		}

		Face face = this.identity.face(viewer, id);
		ServerPlayer target = this.identity.online(id);
		boolean softSteps = target != null && IdentityService.silentStep(target) >= 2;

		if (face.hidden()) {
			return List.of();
		}

		if (face.mob() == null && !face.veiled() && !face.seen() && !softSteps) {
			return null;
		}

		// An invisibility potion still works when someone sees through a cloak.
		boolean revealed = face.seen() && target != null && !target.isSpectator() && !target.hasEffect(MobEffects.INVISIBILITY);
		List<SynchedEntityData.DataValue<?>> values = new ArrayList<>();
		packet.packedItems().forEach(value -> {
			SynchedEntityData.DataValue<?> changed = this.data(face, value, softSteps, revealed);

			if (changed != null) {
				values.add(changed);
			}
		});

		if (values.equals(packet.packedItems())) {
			return null;
		}

		return values.isEmpty() ? List.of() : List.of(new ClientboundSetEntityDataPacket(packet.id(), values));
	}

	/** Gives null for a value that is left out. */
	private SynchedEntityData.@Nullable DataValue<?> data(Face face, SynchedEntityData.DataValue<?> value, boolean softSteps, boolean revealed) {
		int id = value.id();

		if (id == EntityAccessor.omen$sharedFlags().id()) {
			int flags = (Byte) value.value();

			if (face.mob() != null) {
				flags &= ON_FIRE | INVISIBLE | GLOWING;
			}

			if (face.veiled() || softSteps) {
				flags &= ~SPRINTING;
			}

			if (revealed) {
				flags &= ~INVISIBLE;
			}

			return flags == (Byte) value.value() ? value : with(EntityAccessor.omen$sharedFlags(), (byte) flags);
		}

		if (face.mob() != null) {
			// After these come values that mean something else for every kind of mob.
			if (id >= MobShape.sharedData()) {
				return null;
			}

			if (id == EntityAccessor.omen$pose().id()) {
				return with(EntityAccessor.omen$pose(), Pose.STANDING);
			}
		}

		if (!face.veiled()) {
			return value;
		}

		if (id == LivingEntityAccessor.omen$effectParticles().id()) {
			return with(LivingEntityAccessor.omen$effectParticles(), List.of());
		} else if (id == LivingEntityAccessor.omen$arrowCount().id()) {
			return with(LivingEntityAccessor.omen$arrowCount(), 0);
		} else if (id == LivingEntityAccessor.omen$stingerCount().id()) {
			return with(LivingEntityAccessor.omen$stingerCount(), 0);
		} else if (id == PlayerAccessor.omen$leftParrot().id()) {
			return with(PlayerAccessor.omen$leftParrot(), OptionalInt.empty());
		} else if (id == PlayerAccessor.omen$rightParrot().id()) {
			return with(PlayerAccessor.omen$rightParrot(), OptionalInt.empty());
		}

		return value;
	}

	private static <T> SynchedEntityData.DataValue<T> with(EntityDataAccessor<T> accessor, T value) {
		return SynchedEntityData.DataValue.create(accessor, value);
	}

	private @Nullable List<Packet<?>> attributes(ServerPlayer viewer, ClientboundUpdateAttributesPacket packet) {
		MobShape mob = this.face(viewer, packet.getEntityId()).mob();

		if (mob == null) {
			return null;
		}

		ClientboundUpdateAttributesPacket changed = new ClientboundUpdateAttributesPacket(packet.getEntityId(), List.<AttributeInstance>of());
		packet.getValues().stream().filter(value -> mob.hasAttribute(value.attribute())).forEach(changed.getValues()::add);
		return changed.getValues().isEmpty() ? List.of() : List.of(changed);
	}

	private @Nullable List<Packet<?>> event(ServerPlayer viewer, ClientboundEntityEventPacket event) {
		Entity entity = event.getEntity(viewer.level());
		return entity != null && this.face(viewer, entity.getId()).mob() != null && !SHARED_EVENTS.contains(event.getEventId()) ? List.of() : null;
	}

	private @Nullable List<Packet<?>> animation(ServerPlayer viewer, ClientboundAnimatePacket animation) {
		int action = animation.getAction();

		if (action == ClientboundAnimatePacket.WAKE_UP && this.face(viewer, animation.getId()).mob() != null) {
			return List.of();
		}

		// These are the sparks of a hit, on whoever was hit.
		boolean sparks = action == ClientboundAnimatePacket.CRITICAL_HIT || action == ClientboundAnimatePacket.MAGIC_CRITICAL_HIT;
		return sparks && Quiet.hidesParticles(viewer) ? List.of() : null;
	}

	private @Nullable List<Packet<?>> damage(ServerPlayer viewer, ClientboundDamageEventPacket damage) {
		int cause = this.isHidden(viewer, damage.sourceCauseId()) ? NOBODY : damage.sourceCauseId();
		int direct = this.isHidden(viewer, damage.sourceDirectId()) ? NOBODY : damage.sourceDirectId();
		return cause == damage.sourceCauseId() && direct == damage.sourceDirectId() ? null
			: List.of(new ClientboundDamageEventPacket(damage.entityId(), damage.sourceType(), cause, direct, damage.sourcePosition()));
	}

	/** Without this, games show things that a hidden player picks up flying to the player who looks at it. */
	private @Nullable List<Packet<?>> take(ServerPlayer viewer, ClientboundTakeItemEntityPacket take) {
		if (!this.isHidden(viewer, take.getPlayerId())) {
			return null;
		}

		// When only a part of it was taken, they still have to see how much is left.
		if (viewer.level().getEntity(take.getItemId()) instanceof ItemEntity item && !item.getItem().isEmpty()) {
			return List.of(new ClientboundSetEntityDataPacket(item.getId(), Objects.requireNonNullElse(item.getEntityData().getNonDefaultValues(), List.of())));
		}

		return List.of();
	}

	private @Nullable List<Packet<?>> passengers(ServerPlayer viewer, ClientboundSetPassengersPacket packet) {
		int[] kept = Arrays.stream(packet.getPassengers()).filter(id -> !this.isHidden(viewer, id)).toArray();

		if (kept.length == packet.getPassengers().length) {
			return null;
		}

		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());

		try {
			buffer.writeVarInt(packet.getVehicle());
			buffer.writeVarIntArray(kept);
			return List.of(ClientboundSetPassengersPacket.STREAM_CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}

	// The player list

	private @Nullable List<Packet<?>> info(ServerPlayer viewer, ClientboundPlayerInfoUpdatePacket info) {
		EnumSet<ClientboundPlayerInfoUpdatePacket.Action> actions = info.actions();
		List<ClientboundPlayerInfoUpdatePacket.Entry> kept = new ArrayList<>();
		List<Packet<?>> others = new ArrayList<>();
		boolean same = true;

		for (ClientboundPlayerInfoUpdatePacket.Entry told : info.entries()) {
			UUID id = told.profileId();
			Face face = this.identity.face(viewer, id);
			ServerPlayer target = this.identity.online(id);
			ClientboundPlayerInfoUpdatePacket.Entry entry = target == null || target == viewer ? told : TabEntries.withShownMode(told, target);
			same &= entry == told;

			if (face.hasRealEntry() || target == null) {
				kept.add(entry);
			} else if (actions.contains(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER)) {
				others.addAll(TabEntries.listed(target, face, this.identity.anonymousId(id)));
			} else if (!face.hidden()) {
				UUID shown = TabEntries.entityId(id, face);

				if (face.listing() == Face.Listing.SHOWN || this.identity.near(viewer).containsValue(shown)) {
					others.addAll(TabEntries.updated(entry, actions, shown));
				}
			}
		}

		if (same && kept.size() == info.entries().size()) {
			return null;
		}

		if (!kept.isEmpty()) {
			others.addFirst(TabEntries.packet(actions, kept));
		}

		return others;
	}

	private @Nullable List<Packet<?>> infoRemoved(ServerPlayer viewer, ClientboundPlayerInfoRemovePacket info) {
		List<UUID> ids = new ArrayList<>();
		info.profileIds().forEach(id -> ids.addAll(TabEntries.listedIds(id, this.identity.face(viewer, id), this.identity.anonymousId(id))));

		if (ids.equals(info.profileIds())) {
			return null;
		}

		return ids.isEmpty() ? List.of() : List.of(new ClientboundPlayerInfoRemovePacket(ids));
	}

	/** Scores that change tell that someone is here. They are sent again when the player comes back. Others get them under the name that they are shown with. */
	private @Nullable List<Packet<?>> score(ServerPlayer viewer, ClientboundSetScorePacket score) {
		ServerPlayer owner = this.identity.online(score.owner());

		if (owner == null || owner == viewer) {
			return null;
		}

		Face face = this.identity.face(viewer, owner);
		return face.hidden() ? List.of()
			: face.persona() == null ? null
			: List.of(new ClientboundSetScorePacket(face.persona().name(), score.objectiveName(), score.score(), score.display(), score.numberFormat()));
	}

	private @Nullable List<Packet<?>> scoreGone(ServerPlayer viewer, ClientboundResetScorePacket score) {
		ServerPlayer owner = this.identity.online(score.owner());
		Persona persona = owner == null || owner == viewer ? null : this.identity.face(viewer, owner).persona();
		return persona == null ? null : List.of(new ClientboundResetScorePacket(persona.name(), score.objectiveName()));
	}

	private @Nullable List<Packet<?>> suggestions(ServerPlayer viewer, ClientboundCommandSuggestionsPacket packet) {
		List<ClientboundCommandSuggestionsPacket.Entry> result = new ArrayList<>();

		for (ClientboundCommandSuggestionsPacket.Entry entry : packet.suggestions()) {
			ServerPlayer player = this.identity.online(entry.text());
			Face face = player == null ? Face.REAL : this.identity.face(viewer, player);

			if (face.hidden() || face.listing() != Face.Listing.SHOWN) {
				continue;
			}

			result.add(face.persona() == null ? entry : new ClientboundCommandSuggestionsPacket.Entry(face.persona().name(), entry.tooltip()));
		}

		return result.equals(packet.suggestions()) ? null
			: List.of(new ClientboundCommandSuggestionsPacket(packet.id(), packet.start(), packet.length(), result));
	}

	// Messages

	@FunctionalInterface
	private interface Message {
		Packet<?> with(Component text);
	}

	private @Nullable List<Packet<?>> text(ServerPlayer viewer, Component text, Message message) {
		Component changed = this.identity.names.inMessage(viewer, text);
		return changed == text ? null : List.of(message.with(changed));
	}

	private ChatType.Bound names(ServerPlayer viewer, ChatType.Bound chat) {
		Component writer = this.identity.names.ofWriter(viewer, chat.name());
		Component target = chat.targetName().map(name -> this.identity.names.inMessage(viewer, name)).orElse(null);
		return writer == chat.name() && target == chat.targetName().orElse(null) ? chat
			: new ChatType.Bound(chat.chatType(), writer, Optional.ofNullable(target));
	}

	private @Nullable List<Packet<?>> chat(ServerPlayer viewer, ClientboundDisguisedChatPacket chat) {
		Component message = this.identity.names.inMessage(viewer, chat.message());
		ChatType.Bound names = this.names(viewer, chat.chatType());
		return message == chat.message() && names == chat.chatType() ? null : List.of(new ClientboundDisguisedChatPacket(message, names));
	}

	/** Messages with a signature are counted by the game, so they are never left out here. */
	private @Nullable List<Packet<?>> signedChat(ServerPlayer viewer, ClientboundPlayerChatPacket chat) {
		Component message = chat.unsignedContent() == null ? null : this.identity.names.inMessage(viewer, chat.unsignedContent());
		ChatType.Bound names = this.names(viewer, chat.chatType());
		return message == chat.unsignedContent() && names == chat.chatType() ? null : List.of(new ClientboundPlayerChatPacket(
			chat.globalIndex(), chat.sender(), chat.index(), chat.signature(), chat.body(), message, chat.filterMask(), names));
	}
}
