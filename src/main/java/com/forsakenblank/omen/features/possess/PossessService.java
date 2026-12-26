package com.forsakenblank.omen.features.possess;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.net.PossessActPayload;
import com.forsakenblank.omen.net.PossessMovePayload;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;

import org.jspecify.annotations.Nullable;

/**
 * Who is inside of which mob right now. That is a secret: only admins who see hidden players may know it, so everything that
 * finds or shows players has to ask {@link #conceals}.
 */
public final class PossessService {
	/** How far away from the mob something that it shot can still be. */
	private static final double SHOT_RANGE = 128;

	private final OmenServer omen;
	private final Map<UUID, Possession> players = new HashMap<>();
	/** By the object and not by its number, because a singleplayer game has every mob twice with the same one. */
	private final Map<Entity, Possession> mobs = new IdentityHashMap<>();
	/** What was still flying when someone left the mob that shot it. */
	private final Map<Entity, UUID> shots = new WeakHashMap<>();

	public PossessService(OmenServer omen) {
		this.omen = omen;
	}

	// Asking. All of these are quick, and safe to call from mixins.

	private static @Nullable PossessService any() {
		OmenServer omen = OmenServer.get();
		return omen == null || omen.possess.mobs.isEmpty() ? null : omen.possess;
	}

	/** If anyone is inside of a mob. A quick way to skip work that is only needed then. */
	public boolean isAny() {
		return !this.mobs.isEmpty();
	}

	/** Who is inside of this mob, or null. Always null for what is in the game of a player, and not on the server. */
	public static @Nullable Possession in(@Nullable Entity entity) {
		if (!(entity instanceof Mob) || entity.level().isClientSide()) {
			return null;
		}

		PossessService service = any();
		return service == null ? null : service.mobs.get(entity);
	}

	public static boolean isPossessed(@Nullable Entity entity) {
		return in(entity) != null;
	}

	/** If this is a player who is inside of a mob. */
	public static boolean isInside(@Nullable Entity entity) {
		PossessService service = entity instanceof ServerPlayer ? any() : null;
		return service != null && service.players.containsKey(entity.getUUID());
	}

	/**
	 * The player who is responsible for a mob, because they are inside, or for something that it shot while they were. Null when
	 * it was the mob itself.
	 */
	public static @Nullable ServerPlayer behind(@Nullable Entity entity) {
		Possession now = in(entity);

		if (now != null) {
			return now.user();
		}

		OmenServer omen = entity instanceof Projectile && !entity.level().isClientSide() ? OmenServer.get() : null;
		UUID player = omen == null || omen.possess.shots.isEmpty() ? null : omen.possess.shots.get(entity);
		return player == null ? null : omen.server.getPlayerList().getPlayer(player);
	}

	/** If a player must not find out where someone is, because they are inside of a mob. */
	public boolean conceals(ServerPlayer viewer, ServerPlayer target) {
		return viewer != target && this.players.containsKey(target.getUUID()) && !this.omen.identity.seesThrough(viewer);
	}

	/** What kind of mob a player is inside of, or null. Only for people who may know it. */
	public @Nullable Component mobOf(ServerPlayer player) {
		Possession inside = this.players.get(player.getUUID());
		return inside == null ? null : inside.mobName();
	}

	// Going in and out

	void enter(Activation activation, Mob mob) throws RefusedException {
		Possession inside = new Possession(activation, mob);
		// First, because everything that is sent about the player from now on must not tell that they are a spectator.
		this.players.put(inside.user().getUUID(), inside);
		this.mobs.put(mob, inside);

		try {
			this.omen.spectate.start(activation, inside);
		} finally {
			// Something refused it, or went wrong.
			if (!inside.isInside()) {
				this.forget(inside);
			}
		}

		this.omen.identity.changed();
	}

	/** Takes a player out of their mob, if they are in one. */
	void leave(ServerPlayer player) {
		if (this.players.containsKey(player.getUUID())) {
			this.omen.spectate.stop(player, null);
		}
	}

	void forget(Possession inside) {
		this.players.remove(inside.user().getUUID(), inside);

		if (this.mobs.remove(inside.mob(), inside)) {
			inside.level().getEntitiesOfClass(Projectile.class, inside.mob().getBoundingBox().inflate(SHOT_RANGE), shot -> shot.getOwner() == inside.mob())
				.forEach(shot -> this.shots.put(shot, inside.user().getUUID()));
		}

		this.omen.identity.changed();
	}

	// What games send

	public void moved(ServerPlayer player, PossessMovePayload move) {
		Possession inside = this.players.get(player.getUUID());

		if (inside != null && inside.user() == player) {
			// The mob does it, so everyone hears its steps, also when the player inside has a cloak on.
			Quiet.asNobody(() -> inside.moved(move));
		}
	}

	public void clicked(ServerPlayer player, PossessActPayload click) {
		Possession inside = this.players.get(player.getUUID());

		if (inside != null && inside.user() == player) {
			Quiet.asNobody(() -> inside.clicked(click));
		}
	}

	/** A game got an entity for the first time or again. */
	public void shown(ServerPlayer viewer, Entity entity) {
		Possession inside = in(entity);

		if (inside != null) {
			inside.shownTo(viewer);
		}
	}

	// The mob ticks

	/** Runs the tick of an entity. What it does to the speed of a possessed mob is up to the game of the player inside. */
	public static void tick(Entity entity, Runnable tick) {
		Possession inside = in(entity);

		if (inside == null) {
			tick.run();
			return;
		}

		inside.beforeTick();
		tick.run();
		inside.afterTick();
	}
}
