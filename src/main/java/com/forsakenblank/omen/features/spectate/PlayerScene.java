package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.SpectatePayload;

import java.util.Optional;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.jspecify.annotations.Nullable;

/**
 * Watching through the eyes of a player. Follows them through portals and waits while they are dead. Someone who gets
 * hidden, looks like someone else or leaves is lost in the same way, so that it never tells which of those it was.
 */
final class PlayerScene implements Scene {
	private static final int STATS_EVERY = 2;
	/** Abilities and cooldowns count down by themselves in the viewer's game. */
	private static final int ACTIVITY_EVERY = 10;
	private static final int TEXT_EVERY = 40;

	private final OmenServer omen;
	private final UUID target;
	/** Who they looked like at the start. */
	private final UUID look;
	private final String name;
	/** If the viewer's game has the player and was told to look through their eyes. */
	private boolean attached;
	private boolean waiting;
	private ActivityPayload activity = SpectatePayload.NO_ACTIVITY;
	private SpectatePayload sent = SpectatePayload.NOTHING;

	PlayerScene(OmenServer omen, ServerPlayer viewer, ServerPlayer target) {
		this.omen = omen;
		this.target = target.getUUID();
		this.look = omen.identity.look(viewer, target);
		this.name = omen.spectate.nameFor(viewer, target);
	}

	UUID target() {
		return this.target;
	}

	private Component lost() {
		return Text.tr("spectate.lost", "You can no longer watch %s.", this.name);
	}

	@Override
	public void begin(ServerPlayer viewer) {
		viewer.displayClientMessage(Text.tr("spectate.started", "You are watching %s. Sneak to stop.", this.name), true);
		this.tick(viewer);
	}

	@Override
	public @Nullable Component tick(ServerPlayer viewer) {
		ServerPlayer target = this.omen.spectate.body(this.target);

		if (target == null || this.omen.spectate.refusal(viewer, target) != null || !this.omen.identity.look(viewer, target).equals(this.look)) {
			return this.lost();
		}

		this.waiting = !target.isAlive() || target.isRemoved();

		if (this.waiting) {
			this.waitFor(viewer);
		} else {
			this.follow(viewer, target);
		}

		this.showStats(viewer, target);
		return null;
	}

	/** The viewer stays where the player died, until there is a new body to look through. */
	private void waitFor(ServerPlayer viewer) {
		this.attached = false;

		if (viewer.getCamera() != viewer) {
			viewer.setCamera(viewer);
		}

		if (!this.hasOmen(viewer) && this.omen.scheduler.now() % TEXT_EVERY == 0) {
			viewer.displayClientMessage(this.waitingText(), true);
		}
	}

	private Component waitingText() {
		return Text.tr("spectate.waiting", "Waiting for %s to come back. Sneak to stop.", this.name);
	}

	private void follow(ServerPlayer viewer, ServerPlayer target) {
		if (viewer.level() != target.level() && viewer.getCamera() == target) {
			viewer.setCamera(viewer);
		}

		if (viewer.getCamera() != target) {
			this.attached = false;
			// Also takes the viewer there, into another dimension too.
			viewer.setCamera(target);
		}

		// A game ignores a camera that it does not know yet, and the player is only sent to it after the chunk.
		if (!this.omen.identity.isShown(viewer, target)) {
			this.attached = false;
		} else if (!this.attached) {
			this.attached = true;
			viewer.connection.send(new ClientboundSetCameraPacket(target));
		}
	}

	/** After this the viewer's game still looks through the old body. */
	@Override
	public void appeared(ServerPlayer viewer, Entity entity) {
		if (entity.getUUID().equals(this.target)) {
			this.attached = false;
		}
	}

	private boolean hasOmen(ServerPlayer viewer) {
		return this.omen.handshake.hasOmen(viewer.getUUID());
	}

	private void showStats(ServerPlayer viewer, ServerPlayer target) {
		long now = this.omen.scheduler.now();

		if (!this.hasOmen(viewer) || now % STATS_EVERY != 0) {
			return;
		}

		boolean withActivity = now % ACTIVITY_EVERY == 0 || this.sent == SpectatePayload.NOTHING;

		if (withActivity) {
			this.activity = WatchedStats.activity(this.omen, viewer, target);
		}

		SpectatePayload.Stats stats = WatchedStats.of(this.omen, viewer, target);
		Optional<Component> note = this.waiting ? Optional.of(this.waitingText()) : Optional.empty();
		SpectatePayload next = new SpectatePayload(Optional.of(new SpectatePayload.Watched(this.name, note, stats, this.activity)));

		if (!next.sameAs(this.sent, withActivity)) {
			this.sent = next;
			ServerPlayNetworking.send(viewer, next);
		}
	}

	@Override
	public void end(ServerPlayer viewer) {
		if (this.hasOmen(viewer) && !viewer.hasDisconnected()) {
			ServerPlayNetworking.send(viewer, SpectatePayload.NOTHING);
		}
	}
}
