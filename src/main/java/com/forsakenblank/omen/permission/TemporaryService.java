package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** Watches the time of temporary roles and features. Changes to them go through {@link AccessEditor}. */
public final class TemporaryService {
	private static final int TICKS_PER_SECOND = 20;

	private final OmenServer omen;

	public TemporaryService(OmenServer omen) {
		this.omen = omen;
	}

	/** The ones that still count, also the paused ones. */
	public List<TempGrant> of(UUID player) {
		PlayerData data = this.omen.players.get(player);

		if (data.temporary.isEmpty()) {
			return List.of();
		}

		long now = System.currentTimeMillis();
		return data.temporary.stream().filter(grant -> grant.isActive(now)).toList();
	}

	public boolean hasAny(UUID player) {
		return !this.of(player).isEmpty();
	}

	public boolean hasRole(UUID player, String role) {
		return this.of(player).stream().anyMatch(grant -> grant.kind() == TempGrant.Kind.ROLE && grant.target().equals(role));
	}

	/** What temporary grants give for a feature, all of them together, or null when there is none. */
	public @Nullable Grant feature(UUID player, String feature) {
		int levels = Levels.NONE;
		boolean edit = false;
		boolean any = false;

		for (TempGrant grant : this.of(player)) {
			if (grant.kind() == TempGrant.Kind.FEATURE && grant.target().equals(feature)) {
				any = true;
				levels |= grant.levels();
				edit |= grant.edit();
			}
		}

		return any ? Grant.allow(levels, edit) : null;
	}

	/** What a temporary grant is about, in words. */
	public Component describe(TempGrant grant) {
		if (grant.kind() == TempGrant.Kind.ROLE) {
			Role role = this.omen.roles.get(grant.target());
			return Text.tr("temp.role", "the role %s", role == null ? Component.literal(grant.target()) : role.displayName());
		}

		Feature feature = FeatureRegistry.get(grant.target());
		Component name = feature == null ? Component.literal(grant.target()) : feature.name();

		if (grant.levels() == Levels.ALL || feature != null && feature.levels() == 1) {
			return name;
		}

		return Text.tr("temp.levels", "%s (level %s)", name, Levels.format(grant.levels()));
	}

	/** Comes before anything looks at what a joining player may do. */
	public void joining(ServerPlayer player) {
		PlayerData data = this.omen.players.get(player.getUUID());
		long now = System.currentTimeMillis();
		boolean changed = false;

		for (TempGrant grant : data.temporary) {
			changed |= grant.resume(now);
		}

		if (changed) {
			this.omen.players.changed(data);
			this.omen.permissions.accessChanged();
		}
	}

	/** Stops the time of the ones that pause while the player is gone. */
	public void left(ServerPlayer player) {
		UUID id = player.getUUID();
		PlayerData data = this.omen.players.get(id);

		if (data.temporary.isEmpty() || !this.omen.settings.get(TemporarySettings.PAUSE_OFFLINE, id)) {
			return;
		}

		long now = System.currentTimeMillis();
		boolean changed = false;

		for (TempGrant grant : data.temporary) {
			changed |= grant.pause(now);
		}

		if (changed) {
			this.omen.players.changed(data);
		}
	}

	public void tick() {
		if (this.omen.scheduler.now() % TICKS_PER_SECOND != 0) {
			return;
		}

		long now = System.currentTimeMillis();

		for (PlayerData data : List.copyOf(this.omen.players.loaded())) {
			if (data.temporary.isEmpty()) {
				continue;
			}

			List<TempGrant> over = new ArrayList<>(data.temporary.stream().filter(grant -> !grant.isActive(now)).toList());

			if (over.isEmpty()) {
				continue;
			}

			data.temporary.removeAll(over);
			this.omen.players.changed(data);
			this.omen.permissions.accessChanged();
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(data.id);

			for (TempGrant grant : over) {
				Component what = this.describe(grant);
				this.omen.audit.record(Actor.OMEN, "temporary ended", this.omen.players.name(data.id), what.getString(), "");

				if (player != null) {
					player.sendSystemMessage(Text.tr("temp.ended", "Your time with %s is over.", what));
				}
			}
		}
	}
}
