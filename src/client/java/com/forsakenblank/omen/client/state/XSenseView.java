package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.XSensePayload;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Who has an outline because of X-Sense. The server decides that, and this only shows it. */
public final class XSenseView {
	/** How much of the way to the newest place a box goes every tick. */
	private static final double FOLLOW = 0.4;
	private static final double JUMP = 8;
	private static final float LINE_WIDTH = 3;

	private static Map<Integer, Integer> colours = Map.of();
	private static XSensePayload shown = XSensePayload.NOTHING;
	private static final Map<Integer, Vec3> BOXES = new HashMap<>();

	private XSenseView() {
	}

	public static void received(XSensePayload payload) {
		Map<Integer, Integer> next = new HashMap<>();
		payload.marks().forEach(mark -> next.put(mark.entityId(), mark.colour()));
		colours = next;
		shown = payload;
	}

	public static void clear() {
		received(XSensePayload.NOTHING);
		BOXES.clear();
	}

	/** The colour of the outline, or null without one. */
	public static @Nullable Integer colour(Entity entity) {
		return colours.isEmpty() ? null : colours.get(entity.getId());
	}

	/** Players that this game does not have get a box. */
	public static void tick(Minecraft minecraft) {
		if (shown.hidden().isEmpty() || minecraft.level == null) {
			BOXES.clear();
			return;
		}

		BOXES.keySet().retainAll(shown.hidden().stream().map(XSensePayload.Hidden::number).toList());

		for (XSensePayload.Hidden hidden : shown.hidden()) {
			Vec3 last = BOXES.get(hidden.number());
			Vec3 place = last == null || !last.closerThan(hidden.place(), JUMP) ? hidden.place() : last.lerp(hidden.place(), FOLLOW);
			BOXES.put(hidden.number(), place);
			double half = hidden.width() / 2;
			AABB box = new AABB(place.x - half, place.y, place.z - half, place.x + half, place.y + hidden.height(), place.z + half);
			Gizmos.cuboid(box, GizmoStyle.stroke(ARGB.opaque(hidden.colour()), LINE_WIDTH)).setAlwaysOnTop();
		}
	}
}
