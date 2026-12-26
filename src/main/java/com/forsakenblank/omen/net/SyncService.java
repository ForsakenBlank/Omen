package com.forsakenblank.omen.net;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.LimitService;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/** Keeps the players who have Omen up to date about themselves. Sends at most once per tick. */
public final class SyncService {
	private final OmenServer omen;
	private final Set<UUID> access = new HashSet<>();
	private final Set<UUID> activity = new HashSet<>();

	public SyncService(OmenServer omen) {
		this.omen = omen;
	}

	public void accessChanged(ServerPlayer player) {
		this.access.add(player.getUUID());
		this.activity.add(player.getUUID());
	}

	public void activityChanged(ServerPlayer player) {
		this.activity.add(player.getUUID());
	}

	/** Values of settings, cooldowns included, can differ per player and role. So everyone gets theirs again. */
	public void settingsChanged() {
		this.omen.server.getPlayerList().getPlayers().forEach(this::accessChanged);
	}

	public void forget(UUID player) {
		this.access.remove(player);
		this.activity.remove(player);
	}

	public void flush() {
		if (!this.access.isEmpty()) {
			this.receivers(this.access).forEach(player -> ServerPlayNetworking.send(player, this.accessOf(player)));
		}

		if (!this.activity.isEmpty()) {
			this.receivers(this.activity).forEach(player -> ServerPlayNetworking.send(player, this.activityOf(player)));
		}
	}

	private List<ServerPlayer> receivers(Set<UUID> ids) {
		List<ServerPlayer> players = new ArrayList<>();

		for (UUID id : ids) {
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (player != null && this.omen.handshake.hasOmen(id)) {
				players.add(player);
			}
		}

		ids.clear();
		return players;
	}

	private AccessPayload accessOf(ServerPlayer player) {
		UUID id = player.getUUID();
		Actor actor = Actor.of(player);
		List<AccessPayload.FeatureAccess> features = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			int levels = this.omen.permissions.levels(id, feature) | this.lentLevels(player, feature);

			if (levels != Levels.NONE) {
				Map<String, String> settings = new HashMap<>();
				feature.page().settings().forEach(setting -> settings.put(setting.key(), this.valueText(setting, id)));
				features.add(new AccessPayload.FeatureAccess(feature.id(), levels, this.omen.permissions.canEdit(actor, Nodes.feature(feature.id())), settings));
			}
		}

		List<String> nodes = Nodes.single().stream()
			.filter(node -> !Nodes.isForFeatures(node) && this.omen.permissions.allowed(actor, node))
			.toList();
		List<Role> permanent = this.omen.roles.permanentOf(id);
		List<AccessPayload.OwnRole> roles = this.omen.roles.of(id).stream()
			.map(role -> new AccessPayload.OwnRole(role.name(), role.colour(), !permanent.contains(role)))
			.toList();
		return new AccessPayload(this.omen.permissions.isOwner(id), features, nodes, this.omen.identity.seesThrough(player), roles);
	}

	/** A trait that is lent to someone is shown to them like one they have, with that one level. */
	private int lentLevels(ServerPlayer player, Feature feature) {
		int level = feature instanceof Trait trait ? this.omen.features.lentLevel(player, trait) : 0;
		return level == 0 ? Levels.NONE : Levels.only(level);
	}

	private <T> String valueText(Setting<T> setting, UUID player) {
		return setting.type().format(this.omen.settings.get(setting, player));
	}

	/** What a player has on and on cooldown. Also shown to whoever watches them. */
	public ActivityPayload activityOf(ServerPlayer player) {
		List<ActivityPayload.Active> active = new ArrayList<>();

		for (Activation activation : this.omen.features.active(player.getUUID())) {
			active.add(new ActivityPayload.Active(activation.feature().id(), activation.level(), activation.ticksLeft()));
		}

		Map<String, Integer> traits = new HashMap<>();
		List<ActivityPayload.Limit> limits = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			if (this.omen.permissions.levels(player.getUUID(), feature) == Levels.NONE && this.lentLevels(player, feature) == Levels.NONE) {
				continue;
			}

			if (feature instanceof Trait trait) {
				int level = this.omen.features.traitLevel(player, trait);

				if (level > 0) {
					traits.put(trait.id(), level);
				}
			}

			try {
				LimitService.Status status = this.omen.features.limits(player, feature);

				if (!status.isFree()) {
					limits.add(new ActivityPayload.Limit(feature.id(), status.cooldownLeft(), status.chargesLeft(), status.maxCharges(), status.nextCharge()));
				}
			} catch (RefusedException e) {
				// They lost access within this tick, so there is nothing to tell.
			}
		}

		return new ActivityPayload(this.omen.lockdown.isHeld(), active, traits, limits, this.omen.movement.lastMove(player));
	}
}
