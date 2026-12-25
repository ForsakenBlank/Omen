package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.SightPayload;
import com.forsakenblank.omen.weapon.Aim;
import com.forsakenblank.omen.weapon.Zone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the area that a super weapon in the hand would hit, and the ones where own shots come down. */
public final class SightView {
	private static final int READY = 0xFFFFD040;
	private static final int WAITING = 0xFFA0A0A0;
	private static final int FALLING = 0xFFFF4030;
	private static final float LINE_WIDTH = 3;
	private static final int CORNERS = 48;
	/** So that the lines do not lie in the ground. */
	private static final double ABOVE = 0.1;

	private static SightPayload shown = SightPayload.NOTHING;

	private SightView() {
	}

	public static void received(SightPayload payload) {
		shown = payload;
	}

	public static void clear() {
		shown = SightPayload.NOTHING;
	}

	public static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;

		if (player == null || minecraft.level == null) {
			return;
		}

		shown.marks().forEach(zone -> draw(zone, FALLING));
		shown.held().ifPresent(held -> {
			// Worked out here, so that it follows every movement at once.
			Aim aim = Aim.find(player, held.range());

			if (aim.kind() == Aim.Kind.HIT) {
				boolean waits = player.getCooldowns().isOnCooldown(player.getMainHandItem()) || player.getCooldowns().isOnCooldown(player.getOffhandItem());
				draw(Zone.at(player.getEyePosition(), aim.place(), held.size()), waits ? WAITING : READY);
			}
		});
	}

	private static void draw(Zone zone, int colour) {
		double radius = zone.radius() + zone.reach();

		if (zone.isRow()) {
			Vec3 side = zone.side().scale(radius);
			Vec3 along = zone.to().subtract(zone.from()).normalize().scale(zone.reach());
			Vec3 start = zone.from().subtract(along).add(0, ABOVE, 0);
			Vec3 end = zone.to().add(along).add(0, ABOVE, 0);
			line(start.add(side), end.add(side), colour);
			line(end.add(side), end.subtract(side), colour);
			line(end.subtract(side), start.subtract(side), colour);
			line(start.subtract(side), start.add(side), colour);
			return;
		}

		Vec3 before = corner(zone, radius, 0);

		for (int i = 1; i <= CORNERS; i++) {
			Vec3 next = corner(zone, radius, i);
			line(before, next, colour);
			before = next;
		}
	}

	private static Vec3 corner(Zone zone, double radius, int number) {
		double angle = Mth.TWO_PI * number / CORNERS;
		return zone.from().add(Math.cos(angle) * radius, ABOVE, Math.sin(angle) * radius);
	}

	private static void line(Vec3 from, Vec3 to, int colour) {
		Gizmos.line(from, to, colour, LINE_WIDTH).setAlwaysOnTop();
	}
}
