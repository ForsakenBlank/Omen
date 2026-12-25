package com.forsakenblank.omen.event.arena;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.net.ArenaBoxPayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Shows players where arenas are. With Omen their game draws lines, and without it they get particles along the edges near them. */
final class ArenaBoxes {
	private static final int PARTICLE_INTERVAL = 10;
	/** How far away particles are shown, and how far apart. */
	private static final double NEAR = 20;
	private static final double STEP = 1.5;
	private static final int SELECTION_COLOUR = 0xFFFFFF;

	private final OmenServer omen;
	private final Map<UUID, List<ArenaBoxPayload.Box>> told = new HashMap<>();

	ArenaBoxes(OmenServer omen) {
		this.omen = omen;
	}

	void tick(Arenas arenas) {
		boolean particles = this.omen.scheduler.now() % PARTICLE_INTERVAL == 0;

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			List<ArenaBoxPayload.Box> boxes = boxes(arenas, player);

			if (this.omen.handshake.hasOmen(player.getUUID())) {
				if (!boxes.equals(this.told.getOrDefault(player.getUUID(), List.of()))) {
					this.told.put(player.getUUID(), boxes);
					ServerPlayNetworking.send(player, new ArenaBoxPayload(boxes));
				}
			} else if (particles) {
				boxes.forEach(box -> sparkle(player, box));
			}
		}
	}

	private static List<ArenaBoxPayload.Box> boxes(Arenas arenas, ServerPlayer player) {
		List<ArenaBoxPayload.Box> boxes = new ArrayList<>();

		for (Arena arena : arenas.all()) {
			if (arena.box && arena.world == player.level().dimension()) {
				boxes.add(new ArenaBoxPayload.Box(arena.min, arena.max, colour(arena.colour.formatting())));
			}
		}

		Arenas.Selection selection = arenas.selection(player);

		if (selection != null && selection.world() == player.level().dimension()) {
			BlockPos one = selection.first() == null ? selection.second() : selection.first();
			BlockPos two = selection.second() == null ? selection.first() : selection.second();

			if (one != null && two != null) {
				boxes.add(new ArenaBoxPayload.Box(BlockPos.min(one, two), BlockPos.max(one, two), SELECTION_COLOUR));
			}
		}

		return boxes;
	}

	private static int colour(ChatFormatting formatting) {
		Integer colour = formatting.getColor();
		return colour == null ? SELECTION_COLOUR : colour;
	}

	/** Only the pieces of the edges that are near the player. */
	private static void sparkle(ServerPlayer player, ArenaBoxPayload.Box box) {
		DustParticleOptions dust = new DustParticleOptions(box.colour(), 1);
		Vec3 min = Vec3.atLowerCornerOf(box.min());
		Vec3 max = Vec3.atLowerCornerOf(box.max()).add(1, 1, 1);
		Vec3 here = player.position();

		for (double y : new double[] {min.y, max.y}) {
			for (double z : new double[] {min.z, max.z}) {
				for (double x = Math.max(min.x, start(min.x, here.x)); x <= Math.min(max.x, here.x + NEAR); x += STEP) {
					show(player, dust, here, x, y, z);
				}
			}
		}

		for (double x : new double[] {min.x, max.x}) {
			for (double z : new double[] {min.z, max.z}) {
				for (double y = Math.max(min.y, start(min.y, here.y)); y <= Math.min(max.y, here.y + NEAR); y += STEP) {
					show(player, dust, here, x, y, z);
				}
			}

			for (double y : new double[] {min.y, max.y}) {
				for (double z = Math.max(min.z, start(min.z, here.z)); z <= Math.min(max.z, here.z + NEAR); z += STEP) {
					show(player, dust, here, x, y, z);
				}
			}
		}
	}

	/** Keeps the particles in the same places while the player walks. */
	private static double start(double edge, double here) {
		return edge + Math.ceil((here - NEAR - edge) / STEP) * STEP;
	}

	private static void show(ServerPlayer player, DustParticleOptions dust, Vec3 here, double x, double y, double z) {
		if (here.distanceToSqr(x, y, z) <= NEAR * NEAR) {
			player.level().sendParticles(player, dust, false, false, x, y, z, 1, 0, 0, 0, 0);
		}
	}

	void left(UUID player) {
		this.told.remove(player);
	}
}
