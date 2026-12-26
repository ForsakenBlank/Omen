package com.forsakenblank.omen.features.possess;

import java.util.function.Predicate;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** What a player sees through the eyes of a mob. The player's own game picks who is meant, and the server checks if that is possible. */
public final class MobSight {
	/** How far away someone can be for what is aimed at them, such as the beam of a guardian. */
	public static final double AIM_RANGE = 24;
	/** How far a hit reaches from the side of a mob. Mobs have shorter arms than players. */
	private static final double ARM = 2;
	/** Clicks only have to be close. */
	private static final float AIM = 0.1F;

	private MobSight() {
	}

	public static Vec3 look(float yaw, float pitch) {
		return Vec3.directionFromRotation(pitch, yaw);
	}

	public static double reach(Mob mob) {
		return mob.getBbWidth() / 2 + ARM;
	}

	private static @Nullable EntityHitResult hit(Mob mob, Vec3 look, double range, Predicate<Entity> filter) {
		Vec3 eyes = mob.getEyePosition();
		return ProjectileUtil.getEntityHitResult(mob.level(), mob, eyes, wall(mob, look, range), mob.getBoundingBox().expandTowards(look.scale(range)).inflate(1),
			entity -> entity.isAlive() && !entity.isSpectator() && entity.isPickable() && filter.test(entity), AIM);
	}

	/** Where a block ends the view, or how far it goes. */
	private static Vec3 wall(Mob mob, Vec3 look, double range) {
		Vec3 eyes = mob.getEyePosition();
		HitResult hit = mob.level().clip(new ClipContext(eyes, eyes.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
		return hit.getLocation();
	}

	/** Who the mob looks at, or null. */
	public static @Nullable Entity target(Mob mob, Vec3 look, double range) {
		EntityHitResult hit = hit(mob, look, range, entity -> entity instanceof LivingEntity);
		return hit == null ? null : hit.getEntity();
	}

	/** The place that the mob looks at, on a block or on someone. */
	public static Vec3 place(Mob mob, Vec3 look, double range) {
		EntityHitResult hit = hit(mob, look, range, entity -> true);
		return hit == null ? wall(mob, look, range) : hit.getLocation();
	}
}
