package com.forsakenblank.omen.movement;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** How movement of Omen works. The player's own game and the server both use this, so that they agree. */
public final class MovePhysics {
	/** Blocks per tick, as fast as a ladder. */
	public static final double CLIMB_SPEED = 0.1176;
	/** Blocks per tick at power 1. That is about 6 blocks from the ground. */
	private static final double DASH_SPEED = 1;
	/** A dash goes up a little, so that the ground does not slow it down. */
	private static final double DASH_LIFT = 0.2;
	/** What is left of the speed after every tick in the air. */
	private static final double AIR_DRAG = 0.91;
	private static final double FALL_DRAG = 0.98;
	/** A rise never takes longer than this, also without gravity. */
	private static final int LONGEST_RISE = 200;

	private MovePhysics() {
	}

	/** The new speed after a jump in the air. Power 1 is as high as a normal jump. */
	public static Vec3 jump(Player player, double power) {
		Vec3 speed = player.getDeltaMovement();
		return new Vec3(speed.x, Math.max(jumpSpeed(player, power), speed.y), speed.z);
	}

	private static double jumpSpeed(Player player, double power) {
		return player.getAttributeValue(Attributes.JUMP_STRENGTH) * power + player.getJumpBoostPower();
	}

	/** The new speed after a dash the way the player looks, but level. */
	public static Vec3 dash(Player player, double power) {
		Vec3 speed = player.getDeltaMovement();
		double angle = Math.toRadians(player.getYRot());
		Vec3 forward = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
		// A weak dash does not slow down someone who is faster already.
		Vec3 dash = forward.scale(Math.max(DASH_SPEED * power, speed.dot(forward)));
		return new Vec3(dash.x, Math.max(DASH_LIFT, speed.y), dash.z);
	}

	/** How far and how long a player can get with a speed, when they start in the air. */
	public static Rise rise(Player player, double up, double forward) {
		double height = 0;
		int ticks = 0;

		for (double speed = up; speed > 0 && ticks < LONGEST_RISE; speed = (speed - player.getGravity()) * FALL_DRAG) {
			height += speed;
			ticks++;
		}

		return new Rise(Mth.length(height, forward / (1 - AIR_DRAG)), ticks);
	}

	/** @param ticks how long it goes up */
	public record Rise(double distance, int ticks) {
	}

	/** If there is a wall within this distance next to a player or mob. Only blocks count, and not the world border. */
	public static boolean isBesideWall(Entity body, double distance) {
		AABB box = body.getBoundingBox();
		return !body.level().noBlockCollision(body, box.inflate(distance, -0.001, distance));
	}

	/** If a player who does nothing special has their jumps, dashes and climbing time back. Being on the ground is not in here. */
	public static boolean isSettled(Player player) {
		return FluidSurface.isWet(player) || player.isPassenger() || player.getAbilities().flying || player.onClimbable();
	}

	/** If the player moves on their own, so that they can stand on things. */
	public static boolean isOnFoot(Player player) {
		return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping() && !player.getAbilities().flying;
	}

	/** If the player can jump in the air, dash and climb. */
	public static boolean isFree(Player player) {
		return isOnFoot(player) && !player.isFallFlying();
	}
}
