package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.LockdownService;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChatAckPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.game.ServerboundSeenAdvancementsPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * MOD-01: keeps players where they are. The server refuses everything they do, see {@link #refuses} and
 * {@link FreezeRules}. Their own game is told that they have no speed and no reach, so that it does not even try.
 */
public final class FreezeService implements Savable {
	private static final Identifier MODIFIER = Omen.id("frozen");
	/** Nothing of these is left while someone is frozen. */
	private static final List<Holder<Attribute>> STOPPED = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.GRAVITY,
		Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE, Attributes.BLOCK_BREAK_SPEED);
	private static final int TICKS_PER_SECOND = 20;
	/** Pistons and the like only push this far in one tick. Everything further is somebody teleporting them on purpose. */
	private static final double PUSHED = 2;
	private static final double TOLERANCE = 0.01;
	private static final int TITLE_TICKS = 60;

	/** What still works for someone who is frozen. Clicks have their own answer, in {@link FreezeRules} and the mixins. */
	private static final Set<Class<?>> ALLOWED = Set.of(
		ServerboundKeepAlivePacket.class,
		ServerboundPongPacket.class,
		ServerboundPingRequestPacket.class,
		ServerboundResourcePackPacket.class,
		ServerboundClientInformationPacket.class,
		// Omen has its own checks for its payloads.
		ServerboundCustomPayloadPacket.class,
		ServerboundAcceptTeleportationPacket.class,
		ServerboundChatPacket.class,
		ServerboundChatAckPacket.class,
		// Refused with a message, in ModerationRules.
		ServerboundChatCommandPacket.class,
		ServerboundChatCommandSignedPacket.class,
		ServerboundChatSessionUpdatePacket.class,
		ServerboundChunkBatchReceivedPacket.class,
		ServerboundClientCommandPacket.class,
		ServerboundClientTickEndPacket.class,
		ServerboundCommandSuggestionPacket.class,
		ServerboundConfigurationAcknowledgedPacket.class,
		ServerboundContainerClosePacket.class,
		ServerboundPlayerInputPacket.class,
		ServerboundPlayerLoadedPacket.class,
		ServerboundSeenAdvancementsPacket.class,
		ServerboundSetCarriedItemPacket.class,
		ServerboundInteractPacket.class,
		ServerboundPlayerActionPacket.class,
		ServerboundUseItemOnPacket.class,
		ServerboundUseItemPacket.class);

	private final OmenServer omen;
	private final JsonFile file;
	private final Map<UUID, LockdownService.Lock> frozen = new LinkedHashMap<>();
	/** Test dummies. They are never saved. */
	private final Map<UUID, LockdownService.Lock> frozenBots = new LinkedHashMap<>();
	/** Where everyone who is frozen and here has to stay. */
	private final Map<UUID, Anchor> anchors = new LinkedHashMap<>();

	private record Anchor(ServerPlayer body, ServerLevel level, Vec3 place) {
		private static Anchor of(ServerPlayer body) {
			return new Anchor(body, body.level(), body.position());
		}
	}

	public FreezeService(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("frozen.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				json.getAsJsonObject("players").entrySet().forEach(entry -> this.frozen.put(UUID.fromString(entry.getKey()), LockdownService.Lock.read(entry.getValue().getAsJsonObject())));
			} catch (RuntimeException e) {
				this.frozen.clear();
				this.file.keepBroken();
			}
		}
	}

	/** Quick to call from mixins. Also true for a test dummy that is frozen. */
	public static boolean isFrozen(@Nullable Entity entity) {
		OmenServer omen = entity instanceof ServerPlayer ? OmenServer.get() : null;
		return omen != null && omen.freeze.isFrozen(entity.getUUID());
	}

	public boolean isFrozen(UUID player) {
		// The owner cannot be frozen, also not when someone became the owner after it.
		return this.frozen.containsKey(player) && !this.omen.permissions.isOwner(player) || this.frozenBots.containsKey(player);
	}

	/** Everyone who is frozen, also when they are not online. */
	public Map<UUID, LockdownService.Lock> players() {
		return Collections.unmodifiableMap(this.frozen);
	}

	public LockdownService.@Nullable Lock lock(UUID id) {
		LockdownService.Lock lock = this.frozen.get(id);
		return lock == null ? this.frozenBots.get(id) : lock;
	}

	/** If something that a player's game sends has to be ignored. */
	public static boolean refuses(ServerPlayer player, Packet<?> packet) {
		if (!isFrozen(player) || packet instanceof ServerboundMovePlayerPacket || ALLOWED.contains(packet.getClass())) {
			return false;
		}

		// Their game may have moved items already.
		player.containerMenu.sendAllDataToRemote();
		return true;
	}

	// Changing it

	public void freeze(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.FREEZE);

		if (this.omen.permissions.isOwner(target.id())) {
			throw new RefusedException(Text.tr("freeze.owner", "The owner cannot be frozen."));
		}

		if (actor.is(target.id())) {
			throw new RefusedException(Text.tr("freeze.self", "You cannot freeze yourself, because you could not undo it."));
		}

		if (this.isFrozen(target.id())) {
			throw new RefusedException(Text.tr("freeze.already", "%s is already frozen.", target.name()));
		}

		ServerPlayer bot = this.omen.bots.body(target.id());
		LockdownService.Lock lock = new LockdownService.Lock(target.name(), actor.name(), Instant.now().truncatedTo(ChronoUnit.SECONDS));
		(bot == null ? this.frozen : this.frozenBots).put(target.id(), lock);
		ServerPlayer body = bot == null ? this.omen.server.getPlayerList().getPlayer(target.id()) : bot;

		if (body != null) {
			this.start(body);
		}

		this.changed(actor, "freeze", target.name(), "free", "frozen");
	}

	public void unfreeze(Actor actor, NameAndId target) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.FREEZE);

		if (this.frozen.remove(target.id()) == null && this.frozenBots.remove(target.id()) == null) {
			throw new RefusedException(Text.tr("freeze.not", "%s is not frozen.", target.name()));
		}

		Anchor anchor = this.anchors.remove(target.id());

		if (anchor != null) {
			this.release(anchor.body);
		}

		this.changed(actor, "unfreeze", target.name(), "frozen", "free");
	}

	private void changed(Actor actor, String action, String target, String before, String after) {
		this.omen.saves.changed(this);
		this.omen.saves.flush();
		this.omen.audit.record(actor, action, target, before, after);
	}

	// Keeping them there

	/** Ends everything that could still move them or do something for them. */
	private void start(ServerPlayer body) {
		if (!BotService.isBot(body)) {
			this.omen.spectate.stop(body, null);
			this.omen.features.stopAll(body, StopReason.FROZEN);
			body.closeContainer();
		}

		if (body.isSleeping()) {
			body.stopSleepInBed(true, true);
		}

		body.stopRiding();
		body.stopFallFlying();
		body.stopUsingItem();
		// They would teleport to where these land.
		List.copyOf(body.getEnderPearls()).forEach(ThrownEnderpearl::discard);
		body.setDeltaMovement(Vec3.ZERO);
		this.anchors.put(body.getUUID(), Anchor.of(body));
		this.hold(body);
		this.putBack(Anchor.of(body));

		if (!BotService.isBot(body)) {
			this.tell(body);
		}
	}

	/** Takes away what their own game needs for doing anything. The changes are not saved with the player. */
	private void hold(ServerPlayer body) {
		for (Holder<Attribute> attribute : STOPPED) {
			AttributeInstance instance = body.getAttribute(attribute);

			if (instance != null && !instance.hasModifier(MODIFIER)) {
				instance.addTransientModifier(new AttributeModifier(MODIFIER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}

		if (BotService.isBot(body)) {
			return;
		}

		Abilities real = body.getAbilities();
		Abilities told = new Abilities();
		told.invulnerable = real.invulnerable;
		told.flying = real.flying;
		told.mayfly = real.mayfly;
		told.instabuild = real.instabuild;
		// Only used for how wide they see. Without this, standing still would zoom in.
		told.setWalkingSpeed(0);
		told.setFlyingSpeed(0);
		body.connection.send(new ClientboundPlayerAbilitiesPacket(told));
	}

	private void release(ServerPlayer body) {
		for (Holder<Attribute> attribute : STOPPED) {
			AttributeInstance instance = body.getAttribute(attribute);

			if (instance != null) {
				instance.removeModifier(MODIFIER);
			}
		}

		body.resetFallDistance();

		if (!BotService.isBot(body)) {
			body.connection.resetFlyingTicks();
			body.onUpdateAbilities();
			body.sendSystemMessage(Text.tr("freeze.you_free", "You are no longer frozen."));
		}
	}

	private void tell(ServerPlayer player) {
		Component title = Text.tr("freeze.title", "You are frozen").withStyle(ChatFormatting.AQUA);
		player.connection.send(new ClientboundSetTitlesAnimationPacket(5, TITLE_TICKS, 10));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Text.tr("freeze.under", "An admin stopped you. You can still use chat")));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
		player.sendSystemMessage(Text.bad(message()));
	}

	/** Why something did not work. */
	public static Component message() {
		return Text.tr("freeze.you", "You are frozen. You cannot move or do anything until an admin lets you go. You can still use chat.");
	}

	public void tick() {
		if (this.anchors.isEmpty()) {
			return;
		}

		boolean second = this.omen.scheduler.now() % TICKS_PER_SECOND == 0;

		for (Anchor anchor : List.copyOf(this.anchors.values())) {
			ServerPlayer body = anchor.body;

			if (body.isRemoved() || !body.isAlive()) {
				continue;
			}

			boolean moved = body.level() != anchor.level || !body.position().closerThan(anchor.place, TOLERANCE);

			if (moved && (body.level() != anchor.level || !body.position().closerThan(anchor.place, PUSHED))) {
				// An admin brought them somewhere else.
				this.anchors.put(body.getUUID(), Anchor.of(body));
			} else if (moved) {
				this.putBack(anchor);
			}

			if (body.isPassenger()) {
				body.stopRiding();
			}

			body.resetFallDistance();

			if (!BotService.isBot(body)) {
				// Someone who was in the air does not get kicked for flying.
				body.connection.resetFlyingTicks();
			}

			if (second) {
				this.hold(body);

				if (!BotService.isBot(body)) {
					body.displayClientMessage(Text.bad(Text.tr("freeze.bar", "You are frozen by an admin")), true);
				}
			}
		}
	}

	private void putBack(Anchor anchor) {
		if (BotService.isBot(anchor.body)) {
			anchor.body.setPos(anchor.place);
			anchor.body.setDeltaMovement(Vec3.ZERO);
			return;
		}

		anchor.body.connection.teleport(new PositionMoveRotation(anchor.place, Vec3.ZERO, 0, 0), Relative.ROTATION);
		anchor.body.connection.resetPosition();
	}

	// Events

	/** Also for a new body after /kill. */
	public void appeared(ServerPlayer player) {
		if (this.isFrozen(player.getUUID())) {
			this.start(player);
		}
	}

	public void left(UUID player) {
		this.anchors.remove(player);
	}

	/** A test dummy was removed. */
	public void botGone(UUID bot) {
		this.anchors.remove(bot);

		if (this.frozenBots.remove(bot) != null) {
			this.omen.views.changed();
		}
	}

	@Override
	public void save() {
		JsonObject players = new JsonObject();
		this.frozen.forEach((id, lock) -> players.add(id.toString(), lock.write()));
		JsonObject json = new JsonObject();
		json.add("players", players);
		this.file.save(json);
	}
}
