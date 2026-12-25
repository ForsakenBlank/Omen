package com.forsakenblank.omen.features.spectate;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.jspecify.annotations.Nullable;

/** Something that a player watches through a camera: another player, or a death replay. */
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
}
