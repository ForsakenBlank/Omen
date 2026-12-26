package com.forsakenblank.omen.features.tracker;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.net.TrackerPayload;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Points an arrow at a player. The server keeps where they were at the last update, and only sends the direction. Someone
 * who becomes hidden, or looks like someone else, is lost the same way as someone who leaves.
 */
public final class Tracker extends Ability {
	private static final FeatureOption<String> TARGET = new FeatureOption<>("tracked_player", "Player", TrackedPlayerType.INSTANCE, true);
	private static final int POINT_EVERY = 2;
	/** The action bar stays for 3 seconds. */
	private static final int TEXT_EVERY = 10;
	private static final int HEARTBEAT_EVERY = 30;
	private static final double HERE = 2;
	private static final float SMALL_TURN = 0.5F;
	/** From straight ahead, going to the right. */
	private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

	private final List<Setting<Long>> updates = List.of(this.update(1, 60), this.update(2, 10), this.update(3, 0));
	private final Setting<Boolean> heartbeat = this.setting(Setting.of("heartbeat", BooleanType.INSTANCE, false)
		.name("Heartbeat for the target")
		.describe("The player who is tracked hears a heartbeat, and so knows that someone is after them."));

	private final Map<UUID, Trail> trails = new HashMap<>();

	public Tracker() {
		super(FeatureInfo.of("tracker", "Tracker", Items.COMPASS)
			.describe("An arrow that points at a player. 1: updates every 60 seconds. 2: every 10 seconds. 3: always, with the distance and height.")
			.levels(3, 3)
			.command("tracker")
			.option(TARGET), true);
	}

	private Setting<Long> update(int level, int seconds) {
		return this.setting(Setting.of("update_" + level, new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Updates at level " + level)
			.describe("How long it takes before the arrow points at where the player is now. 0 is always."));
	}

	/** What is known about someone who is tracked. */
	private static final class Trail {
		private final UUID target;
		/** Who they looked like when it started. */
		private final UUID look;
		private final Component name;
		private long nextUpdate;
		/** Null while they are in another dimension. */
		private @Nullable Vec3 place;
		/** The world of that place. */
		private @Nullable Level world;
		/** Someone inside of smoke or of a mob is not found, and nothing is known from before. */
		private boolean unseen;
		private TrackerPayload sent = TrackerPayload.NOTHING;

		private Trail(UUID target, UUID look, Component name) {
			this.target = target;
			this.look = look;
			this.name = name;
		}
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(Stream.concat(
			OnlineNames.get().filter(name -> !name.equals(player.getGameProfile().name())),
			omen.dummies.all().stream().map(Dummy::name)), builder);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		String name = name(activation);
		ServerPlayer player = activation.player();
		ServerPlayer target = find(activation.omen(), player, name);

		if (target == player) {
			throw new RefusedException(Text.tr("tracker.self", "You are right here."));
		}

		if (target == null) {
			throw new RefusedException(Text.tr("tracker.unknown", "There is no player called %s online.", name));
		}
	}

	private static String name(Activation activation) {
		return Objects.requireNonNull(activation.options().get(TARGET));
	}

	/** By the name that the player knows them by. Gives null for someone who is hidden, so that it sounds like they are not here. */
	private static @Nullable ServerPlayer find(OmenServer omen, ServerPlayer player, String name) {
		ServerPlayer found = omen.identity.byShownName(player, name, omen.server.getPlayerList().getPlayerByName(name));

		if (found == null) {
			return omen.dummies.body(name);
		}

		return found == player || omen.identity.looksLikePlayer(player, found) ? found : null;
	}

	@Override
	protected void start(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		Trail before = this.trails.get(player.getUUID());

		// After leaving the End, it goes on with the same player.
		if (before != null) {
			before.nextUpdate = 0;
			return;
		}

		ServerPlayer target = find(omen, player, name(activation));

		if (target != null) {
			this.trails.put(player.getUUID(), new Trail(target.getUUID(), omen.identity.look(player, target), Component.literal(omen.identity.nameFor(player, target))));
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		ServerPlayer player = activation.player();

		if (reason == StopReason.RESPAWNED) {
			return;
		}

		if (this.trails.remove(player.getUUID()) != null && !player.hasDisconnected() && activation.omen().handshake.hasOmen(player.getUUID())) {
			ServerPlayNetworking.send(player, TrackerPayload.NOTHING);
		}
	}

	@Override
	protected void forget(UUID player) {
		this.trails.remove(player);
	}

	@Override
	protected void tick(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();
		Trail trail = this.trails.get(player.getUUID());
		ServerPlayer target = trail == null ? null : target(omen, player, trail);

		if (target == null) {
			player.sendSystemMessage(Text.tr("tracker.lost", "You lost track of %s.", trail == null ? name(activation) : trail.name));
			omen.features.stop(activation, StopReason.BROKEN);
			return;
		}

		long now = omen.scheduler.now();
		boolean live = activation.level() == this.levels();

		if (now >= trail.nextUpdate) {
			long wait = activation.setting(this.updates.get(activation.level() - 1));
			trail.nextUpdate = now + (wait == 0 ? 1 : MovementService.ticks(wait));
			locate(omen, player, target, trail);
		}

		if (activation.setting(this.heartbeat) && now % HEARTBEAT_EVERY == 0) {
			target.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WARDEN_HEARTBEAT), SoundSource.PLAYERS,
				target.getX(), target.getY(), target.getZ(), 1, 1, target.getRandom().nextLong()));
		}

		if (omen.handshake.hasOmen(player.getUUID())) {
			if (now % POINT_EVERY == 0) {
				this.point(player, trail, live);
			}
		} else if (now % TEXT_EVERY == 0) {
			player.displayClientMessage(text(player, trail, live, true), true);
		}
	}

	/** Someone inside of smoke or of a mob cannot be found, so the arrow keeps pointing at where they were before. */
	private static void locate(OmenServer omen, ServerPlayer player, ServerPlayer target, Trail trail) {
		if (trail.world != player.level()) {
			trail.place = null;
		}

		boolean isHere = target.level() == player.level();
		trail.world = player.level();

		if (isHere && (omen.smoke.conceals(player, target) || omen.possess.conceals(player, target))) {
			trail.unseen = trail.place == null;
			return;
		}

		trail.unseen = false;
		trail.place = isHere ? target.position() : null;
	}

	/** Null when the player may no longer know where they are. */
	private static @Nullable ServerPlayer target(OmenServer omen, ServerPlayer player, Trail trail) {
		ServerPlayer target = omen.server.getPlayerList().getPlayer(trail.target);

		if (target == null) {
			return omen.bots.body(trail.target);
		}

		return omen.identity.looksLikePlayer(player, target) && omen.identity.look(player, target).equals(trail.look) ? target : null;
	}

	private void point(ServerPlayer player, Trail trail, boolean live) {
		Vec3 way = trail.place == null ? null : trail.place.subtract(player.position());
		TrackerPayload next = way == null || isHere(way)
			? new TrackerPayload(TrackerPayload.State.NO_DIRECTION, text(player, trail, live, false), 0)
			: new TrackerPayload(TrackerPayload.State.POINTING, text(player, trail, live, false), yaw(way));

		boolean same = next.state() == trail.sent.state() && next.text().equals(trail.sent.text())
			&& Math.abs(Mth.degreesDifference(next.yaw(), trail.sent.yaw())) < SMALL_TURN;

		if (!same) {
			trail.sent = next;
			ServerPlayNetworking.send(player, next);
		}
	}

	private static boolean isHere(Vec3 way) {
		return way.horizontalDistanceSqr() < HERE * HERE;
	}

	private static float yaw(Vec3 way) {
		return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
	}

	/** @param withArrow for players without Omen, who only have this text */
	private static Component text(ServerPlayer player, Trail trail, boolean live, boolean withArrow) {
		if (trail.unseen) {
			return Text.tr("tracker.unseen", "%s cannot be found right now", trail.name);
		}

		if (trail.place == null) {
			return Text.tr("tracker.other_world", "%s is in another dimension", trail.name);
		}

		Vec3 way = trail.place.subtract(player.position());
		MutableComponent text = Component.empty();

		if (withArrow && !isHere(way)) {
			float turn = Mth.positiveModulo(yaw(way) - player.getYRot(), 360);
			text.append(ARROWS[Math.round(turn / 45) % ARROWS.length] + " ");
		}

		if (live) {
			int height = Mth.floor(way.y + 0.5);
			int distance = (int) Math.round(way.length());
			return text.append(height == 0 ? Text.tr("tracker.live_level", "%s: %s blocks", trail.name, distance)
				: height > 0 ? Text.tr("tracker.live_up", "%s: %s blocks, %s up", trail.name, distance, height)
				: Text.tr("tracker.live_down", "%s: %s blocks, %s down", trail.name, distance, -height));
		}

		return text.append(isHere(way) ? Text.tr("tracker.here", "%s was seen here", trail.name) : trail.name);
	}
}
