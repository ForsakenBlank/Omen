package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.ArenaBoxPayload;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;

/** Draws the lines around arenas. The server says which ones are in this dimension. */
public final class ArenaBoxView {
	private static final float LINE_WIDTH = 3;
	/** So that the lines do not lie in the sides of the blocks. */
	private static final double GAP = 0.02;

	private static ArenaBoxPayload shown = new ArenaBoxPayload(List.of());

	private ArenaBoxView() {
	}

	public static void received(ArenaBoxPayload payload) {
		shown = payload;
	}

	public static void clear() {
		shown = new ArenaBoxPayload(List.of());
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level != null) {
			shown.boxes().forEach(box -> Gizmos.cuboid(AABB.encapsulatingFullBlocks(box.min(), box.max()).inflate(GAP), GizmoStyle.stroke(ARGB.opaque(box.colour()), LINE_WIDTH)));
		}
	}
}
