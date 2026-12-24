package com.forsakenblank.omen.client.movement;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.wallclimb.WallClimb;
import com.forsakenblank.omen.movement.FluidSurface;
import com.forsakenblank.omen.movement.MoveEffects;
import com.forsakenblank.omen.movement.MovePhysics;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.net.MovePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Double jump, dash, climbing and walking on water, on the player's own game. Everything happens right away, and the server
 * is told so that it can check it. See {@link MovementService} for the other side.
 *
 * <p>Every tick goes in this order: {@link #beforeInput}, {@link #beforeMoving}, Minecraft moves the player,
 * {@link #afterMoving}, and then Minecraft tells the server where the player is.
 */
public final class ClientMovement {
	/** How close a wall has to be to hang on to it. */
	private static final double WALL_DISTANCE = 0.05;
	/** How long nothing starts again after the server refused it. */
	private static final int REFUSED_TICKS = 20;

	private static final OwnTrait JUMP = new OwnTrait(Features.DOUBLE_JUMP);
	private static final OwnTrait DASH = new OwnTrait(Features.DASH);
	private static final OwnTrait CLIMB = new OwnTrait(Features.WALL_CLIMB);
	private static final OwnTrait WATER = new OwnTrait(Features.WATER_WALKER);

	private static int lastMove;
	private static int refused;
	private static boolean jumpWasDown;

	/** What was used since the player was on the ground. */
	private static int jumps;
	private static int dashes;
	private static int climbed;
	/** If a use of climbing goes on, which lasts until landing. */
	private static boolean climbing;
	private static boolean onWall;
	private static boolean hanging;
	/** If a use of walking on water goes on, which lasts until the player is on land or sinks. */
	private static boolean onWater;
	private static boolean waterReady;

	private ClientMovement() {
	}

	/** At the start of the tick, before the keys are read again. */
	public static void beforeInput(LocalPlayer player) {
		jumpWasDown = player.input.keyPresses.jump();
	}

	/** Minecraft has done everything with the keys that it wants to, such as starting to fly. The player has not moved yet. */
	public static void beforeMoving(LocalPlayer player) {
		boolean dashPressed = OmenKeys.takeDash();

		if (refused > 0) {
			refused--;
		}

		if (player.onGround() || MovePhysics.isSettled(player)) {
			jumps = 0;
			dashes = 0;
			climbed = 0;
			// The server does the same, so it does not have to be told.
			climbing = false;
			onWall = false;
			hanging = false;
		}

		boolean free = MovePhysics.isFree(player);
		climb(player, free);

		if (free && !onWall && player.input.keyPresses.jump() && !jumpWasDown) {
			jump(player);
		}

		if (free && dashPressed) {
			dash(player);
		}

		waterReady = !onWater && refused == 0 && WATER.level() > 0 && MovePhysics.isOnFoot(player) && WATER.isReady(player);
	}

	private static void jump(LocalPlayer player) {
		if (player.onGround() || MovePhysics.isSettled(player) || JUMP.level() == 0 || jumps >= JUMP.setting(Features.DOUBLE_JUMP.jumps) || !JUMP.isReady(player)) {
			return;
		}

		jumps++;
		JUMP.used(send(MovePayload.Kind.JUMP));
		player.setDeltaMovement(MovePhysics.jump(player, JUMP.setting(Features.DOUBLE_JUMP.power)));
		player.resetFallDistance();
		puff(player, MoveEffects.JUMP_SOUND, MoveEffects.JUMP_PITCH);
	}

	private static void dash(LocalPlayer player) {
		if (DASH.level() == 0 || dashes >= DASH.setting(Features.DASH.dashes)) {
			return;
		}

		try {
			DASH.requireReady(player);
		} catch (RefusedException e) {
			player.displayClientMessage(Text.bad(e.reason()), true);
			return;
		}

		dashes++;
		letGo();
		DASH.used(send(MovePayload.Kind.DASH));
		player.setDeltaMovement(MovePhysics.dash(player, DASH.setting(Features.DASH.power)));
		// Otherwise the ground takes half of the speed right away.
		player.setOnGround(false);
		player.resetFallDistance();
		puff(player, MoveEffects.DASH_SOUND, MoveEffects.DASH_PITCH);
	}

	private static void climb(LocalPlayer player, boolean free) {
		int level = CLIMB.level();
		boolean crouches = player.isShiftKeyDown();
		boolean canHang = crouches && level >= WallClimb.HANGS;

		if (!free || level == 0 || refused > 0 || MovePhysics.isSettled(player) || !hasClimbingTime(level) || !holdsOn(player, crouches, canHang)
			|| !climbing && !CLIMB.isReady(player)) {
			letGo();
			return;
		}

		if (!onWall) {
			onWall = true;
			int move = send(MovePayload.Kind.CLIMB);

			if (!climbing) {
				climbing = true;
				CLIMB.used(move);
			}
		}

		climbed++;
		hanging = canHang;
		Vec3 speed = player.getDeltaMovement();
		player.setDeltaMovement(hanging ? Vec3.ZERO : new Vec3(speed.x, MovePhysics.CLIMB_SPEED, speed.z));
		player.resetFallDistance();
	}

	private static boolean hasClimbingTime(int level) {
		long time = CLIMB.setting(Features.WALL_CLIMB.time(level));
		return time == 0 || climbed < MovementService.ticks(time);
	}

	/** Walking into a wall takes hold of it. Crouching on a wall keeps hold without walking. */
	private static boolean holdsOn(LocalPlayer player, boolean crouches, boolean canHang) {
		boolean walksInto = player.horizontalCollision && !player.minorHorizontalCollision && player.input.getMoveVector().lengthSquared() > 0;

		if (!walksInto && !(onWall && canHang)) {
			return false;
		}

		// Sneaking along a wall on the ground, or standing in a corner under a low ceiling, is not climbing.
		if (player.onGround() && (crouches || !player.level().noCollision(player, player.getBoundingBox().move(0, MovePhysics.CLIMB_SPEED, 0).deflate(1.0E-7)))) {
			return false;
		}

		return MovePhysics.isBesideWall(player, WALL_DISTANCE);
	}

	private static void letGo() {
		hanging = false;

		if (onWall) {
			onWall = false;
			send(MovePayload.Kind.LET_GO);
		}
	}

	/** The player has moved, and the server does not know yet. */
	public static void afterMoving(LocalPlayer player) {
		boolean onFluid = player.onGround() && FluidSurface.under(player) != null;

		if (onWater) {
			boolean ends = player.onGround() && !onFluid || WATER.level() == 0 || !MovePhysics.isOnFoot(player) || MovePhysics.isSettled(player);
			onWater = !ends;
		} else if (onFluid && waterReady) {
			onWater = true;
			WATER.used(send(MovePayload.Kind.STEP_ON_FLUID));
		}
	}

	/** The level that holds the player up on water now, or 0. */
	public static int waterLevel() {
		return onWater || waterReady ? WATER.level() : 0;
	}

	/** If the player hangs still on a wall, so that walking does nothing. */
	public static boolean isHanging() {
		return hanging;
	}

	/** The server does not allow climbing or standing on water now. */
	public static void refused() {
		refused = REFUSED_TICKS;
		climbing = false;
		onWall = false;
		hanging = false;
		onWater = false;
		waterReady = false;
	}

	/** Another server or world. */
	public static void clear() {
		refused();
		refused = 0;
		jumps = 0;
		dashes = 0;
		climbed = 0;
		lastMove = 0;
		JUMP.clear();
		DASH.clear();
		CLIMB.clear();
		WATER.clear();
	}

	private static int send(MovePayload.Kind kind) {
		lastMove++;
		ClientPlayNetworking.send(new MovePayload(lastMove, kind));
		return lastMove;
	}

	/** Others get this from the server. */
	private static void puff(LocalPlayer player, SoundEvent sound, float pitch) {
		player.playSound(sound, MoveEffects.VOLUME, pitch);
		RandomSource random = player.getRandom();

		for (int i = 0; i < MoveEffects.SMOKE; i++) {
			player.level().addParticle(ParticleTypes.SMOKE,
				player.getX() + random.nextGaussian() * MoveEffects.SPREAD,
				player.getY() + MoveEffects.HEIGHT + random.nextGaussian() * MoveEffects.HEIGHT,
				player.getZ() + random.nextGaussian() * MoveEffects.SPREAD,
				random.nextGaussian() * MoveEffects.SPEED, random.nextGaussian() * MoveEffects.SPEED, random.nextGaussian() * MoveEffects.SPEED);
		}
	}
}
