package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.weapon.Aim;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Finds who someone looks at. Never someone who they may not know about. */
public final class NullSight {
	/** How far next to someone still counts as looking at them, and how much more that is for each block of distance. */
	private static final double NEXT_TO = 0.4;
	private static final double FURTHER = 0.02;

	private NullSight() {
	}

	/** A player who is looked at, from far away. Gives null for someone who looks like a mob, because that would tell who it is. */
	public static @Nullable ServerPlayer player(ServerPlayer viewer, double range) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return null;
		}

		// Fake players are in here too.
		ServerPlayer best = null;
		double closest = Double.MAX_VALUE;
		double free = free(viewer, range);

		for (ServerPlayer other : viewer.level().players()) {
			double distance = isPossible(omen, viewer, other) && omen.identity.looksLikePlayer(viewer, other) ? hit(viewer, other, free) : -1;

			if (distance >= 0 && distance < closest) {
				best = other;
				closest = distance;
			}
		}

		return best;
	}

	/** Anyone who is looked at, also mobs. */
	public static @Nullable LivingEntity anyone(ServerPlayer viewer, double range) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return null;
		}

		LivingEntity best = null;
		double closest = Double.MAX_VALUE;
		double free = free(viewer, range);
		Vec3 eyes = viewer.getEyePosition();
		AABB area = new AABB(eyes, eyes.add(viewer.getLookAngle().scale(free))).inflate(2);

		for (LivingEntity other : viewer.level().getEntitiesOfClass(LivingEntity.class, area, other -> isPossible(omen, viewer, other))) {
			double distance = hit(viewer, other, free);

			if (distance >= 0 && distance < closest) {
				best = other;
				closest = distance;
			}
		}

		return best;
	}

	/** How far someone can look until there is a block. */
	private static double free(ServerPlayer viewer, double range) {
		Aim aim = Aim.find(viewer, range);
		return aim.kind() == Aim.Kind.HIT ? aim.place().distanceTo(viewer.getEyePosition()) : range;
	}

	private static boolean isPossible(OmenServer omen, ServerPlayer viewer, LivingEntity other) {
		return other != viewer && other.isAlive() && !other.isSpectator() && !(other instanceof ArmorStand)
			&& !(other instanceof ServerPlayer player && !omen.identity.mayKnow(viewer, player)) && !omen.army.isOwn(viewer, other)
			&& !omen.smoke.isBetween(viewer, other);
	}

	/** How far away someone is, or -1 when they are not looked at. */
	private static double hit(ServerPlayer viewer, Entity other, double free) {
		Vec3 eyes = viewer.getEyePosition();
		Vec3 look = viewer.getLookAngle();
		double distance = other.getBoundingBox().getCenter().subtract(eyes).dot(look);

		// The block that they stand in front of can be a bit closer than their middle.
		if (distance <= 0 || distance > free + 1) {
			return -1;
		}

		AABB box = other.getBoundingBox().inflate(NEXT_TO + distance * FURTHER);
		return box.contains(eyes) || box.clip(eyes, eyes.add(look.scale(free + 1))).isPresent() ? distance : -1;
	}
}
