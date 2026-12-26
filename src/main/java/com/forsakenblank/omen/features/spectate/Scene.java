package com.forsakenblank.omen.features.spectate;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.jspecify.annotations.Nullable;

/** Something that a player watches through a camera: another player, a death replay, or the eyes of a mob that they control. */
public interface Scene {
	/** The viewer is a spectator now and is taken to the scene. */
	void begin(ServerPlayer viewer);

	/** Every tick. Gives the reason when there is nothing left to watch, and null to go on. */
	@Nullable Component tick(ServerPlayer viewer);

	/** The viewer's game was told about this entity, for the first time or again. */
	default void appeared(ServerPlayer viewer, Entity entity) {
	}

	/** Takes away what only the viewer got. Their own camera is back already. */
	void end(ServerPlayer viewer);

	/**
	 * If the viewer does nothing but watch. Then sneaking ends it at once, something else to watch can take its place, and it
	 * cannot start right after a fight.
	 */
	default boolean isOnlyWatched() {
		return true;
	}

	/** How the viewer is put back. Normally exactly as they were. Comes after {@link #end}. */
	default Away wayBack(ServerPlayer viewer, Away before) {
		return before;
	}

	/** The viewer is back, and everything is normal again. Does not come for someone who died meanwhile. */
	default void over(ServerPlayer viewer) {
	}
}
