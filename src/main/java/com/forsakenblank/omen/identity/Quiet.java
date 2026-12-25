package com.forsakenblank.omen.identity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import org.jspecify.annotations.Nullable;

/**
 * Knows whose actions are being worked on right now. Sounds, particles and vibrations that come out of them belong to that
 * player, so that they can be kept from everyone who may not know about them. Only used on the server thread.
 */
public final class Quiet {
	private static @Nullable ServerPlayer actor;
	/** The arrow, pearl or other projectile that moves right now. */
	private static @Nullable Projectile flying;

	private Quiet() {
	}

	/** The player behind what an entity does: themselves, or who shot it. */
	public static @Nullable ServerPlayer actorOf(@Nullable Entity entity) {
		if (entity instanceof ServerPlayer player) {
			return player;
		}

		// Looking up who shot something takes a moment, so only do it when it can matter.
		return entity instanceof Projectile projectile && IdentityService.anyoneCloaked() && projectile.getOwner() instanceof ServerPlayer shooter ? shooter : null;
	}

	/** Who is behind what happens right now, or null when it is no player. Also knows who shot the projectile that did it. */
	public static @Nullable ServerPlayer current() {
		return actor == null && flying != null && flying.getOwner() instanceof ServerPlayer shooter ? shooter : actor;
	}

	/** Remembers a projectile while it moves. Who shot it is only looked up when that matters. Gives what was remembered before. */
	public static @Nullable Projectile fly(@Nullable Projectile projectile) {
		Projectile before = flying;
		flying = projectile;
		return before;
	}

	/** From now on, everything that happens is because of this player. Gives what has to be handed to {@link #leave}. */
	public static @Nullable ServerPlayer enter(@Nullable ServerPlayer player) {
		ServerPlayer before = actor;

		if (player != null) {
			actor = player;
		}

		return before;
	}

	public static void leave(@Nullable ServerPlayer before) {
		actor = before;
	}

	/** For commands. What {@code /playsound} does is meant for everyone, also when someone hidden typed it. */
	public static void asNobody(Runnable action) {
		ServerPlayer before = actor;
		actor = null;

		try {
			action.run();
		} finally {
			actor = before;
		}
	}

	/** If a sound or effect in the world has to be kept from a player. {@code cause} is who made it, when Minecraft knows. */
	public static boolean hidesFrom(ServerPlayer viewer, @Nullable Entity cause) {
		return isKeptFrom(viewer, cause instanceof ServerPlayer player ? player : actor, IdentityService.HIDDEN);
	}

	/** If particles have to be kept from a player. */
	public static boolean hidesParticles(ServerPlayer viewer) {
		return isKeptFrom(viewer, actor, IdentityService.VEILED);
	}

	private static boolean isKeptFrom(ServerPlayer viewer, @Nullable ServerPlayer maker, int level) {
		IdentityService identity = IdentityService.get();
		return maker != null && maker != viewer && identity != null && IdentityService.cloak(maker) >= level && !identity.seesThrough(viewer);
	}

	/** If nothing that listens for vibrations may notice this. */
	public static boolean hidesVibration(@Nullable Entity source) {
		ServerPlayer maker = actorOf(source);
		return IdentityService.isHidden(maker) || IdentityService.isHidden(actor) || source == maker && IdentityService.silentStep(maker) >= IdentityService.HIDDEN;
	}
}
