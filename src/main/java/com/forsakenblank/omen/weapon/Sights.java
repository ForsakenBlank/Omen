package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.net.SightPayload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/** Tells players with Omen how large the area is that they aim at, and where their own shots come down. Their game draws it. */
final class Sights {
	private static final int CHECK_EVERY = 4;

	private final OmenServer omen;
	/** What each player was told last. Only has players who see something. */
	private final Map<UUID, SightPayload> told = new HashMap<>();

	Sights(OmenServer omen) {
		this.omen = omen;
	}

	void tick() {
		if (this.omen.scheduler.now() % CHECK_EVERY != 0) {
			return;
		}

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			if (!this.omen.handshake.hasOmen(player.getUUID())) {
				continue;
			}

			SightPayload now = this.sight(player);
			SightPayload before = now.isEmpty() ? this.told.remove(player.getUUID()) : this.told.put(player.getUUID(), now);

			if (!now.equals(before) && !(now.isEmpty() && before == null)) {
				ServerPlayNetworking.send(player, now);
			}
		}
	}

	private SightPayload sight(ServerPlayer player) {
		List<Zone> marks = this.omen.weapons.strikes().stream()
			.filter(strike -> strike.shooterId().equals(player.getUUID()) && strike.level() == player.level())
			.map(Strike::zone)
			.toList();
		Optional<SightPayload.Held> held = this.held(player, InteractionHand.MAIN_HAND);
		return new SightPayload(held.isPresent() ? held : this.held(player, InteractionHand.OFF_HAND), marks);
	}

	private Optional<SightPayload.Held> held(ServerPlayer player, InteractionHand hand) {
		return this.omen.items.entryOf(player.getItemInHand(hand)) instanceof SavedItem weapon && weapon.kind() instanceof WeaponKind kind && kind.isAimed() && kind.isAllowed(this.omen, player, weapon)
			? Optional.of(new SightPayload.Held(kind.range(weapon), kind.size(weapon)))
			: Optional.empty();
	}

	void left(UUID player) {
		this.told.remove(player);
	}
}
