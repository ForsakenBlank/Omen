package com.forsakenblank.omen.movement;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** What an Enderman does when it teleports. */
public final class TeleportEffects {
	private static final int PARTICLES = 40;

	private TeleportEffects() {
	}

	/** @param place where the player leaves from or arrives */
	public static void show(ServerPlayer player, Vec3 place) {
		ServerLevel level = player.level();
		level.playSound(null, place.x, place.y, place.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
		level.sendParticles(ParticleTypes.PORTAL, place.x, place.y + player.getBbHeight() / 2, place.z, PARTICLES, 0.3, player.getBbHeight() / 4, 0.3, 0.5);
		level.gameEvent(GameEvent.TELEPORT, place, GameEvent.Context.of(player));
	}
}
