package com.forsakenblank.omen.client.movement;

import com.forsakenblank.omen.features.possess.MobDrive;
import com.forsakenblank.omen.features.possess.MobSight;
import com.forsakenblank.omen.features.possess.power.PowerKind;
import com.forsakenblank.omen.net.PossessActPayload;
import com.forsakenblank.omen.net.PossessMovePayload;
import com.forsakenblank.omen.net.PossessPayload;
import com.forsakenblank.omen.net.PossessPlacePayload;
import com.forsakenblank.omen.net.PossessPushPayload;
import com.forsakenblank.omen.net.PossessWaitPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Controls the mob that the player is inside of, on the player's own game. It moves right away, so it feels the same with any
 * ping, and the server is told where it is so that it can check it. See {@code Possession} for the other side.
 *
 * <p>For Minecraft, this game decides where the mob is, like for a horse that the player rides. So what the server sends about
 * its place is ignored, apart from {@link PossessPlacePayload}.
 */
public final class MobSteering {
	/** Someone who stands still says so now and then, in case the server thinks something else. */
	private static final int QUIET_TICKS = 10;

	private static PossessPayload.@Nullable Inside inside;
	/** For the mob as this game has it now. That is another object when the game got it again. */
	private static @Nullable MobDrive drive;
	private static int number;

	private static @Nullable PossessMovePayload sent;
	private static int quiet;
	private static boolean useClicked;
	private static boolean useWasDown;
	private static int sneaked;
	private static int attackWait;
	private static int powerWait;
	private static int powerWaited;

	private MobSteering() {
	}

	// What the server says

	public static void received(PossessPayload payload) {
		boolean was = inside != null;
		clear();
		inside = payload.inside().orElse(null);

		if (inside != null) {
			number = inside.number();
			putAt(inside.place());
		} else if (was) {
			lookAsPlayer();
		}
	}

	public static void placed(PossessPlacePayload payload) {
		if (inside != null) {
			number = payload.number();
			putAt(payload.place());
		}
	}

	private static void putAt(Vec3 place) {
		MobDrive now = drive();

		if (now != null) {
			now.stop();
			now.mob().absSnapTo(place.x, place.y, place.z);
		}
	}

	public static void pushed(PossessPushPayload payload) {
		MobDrive now = drive();

		if (now != null) {
			now.push(payload.speed());
		}
	}

	public static void waits(PossessWaitPayload payload) {
		attackWait = payload.attack();

		if (payload.power() > powerWait) {
			powerWaited = payload.power();
		}

		powerWait = payload.power();
	}

	public static void clear() {
		if (drive != null) {
			drive.release();
		}

		inside = null;
		drive = null;
		sent = null;
		quiet = 0;
		useClicked = false;
		useWasDown = false;
		sneaked = 0;
		attackWait = 0;
		powerWait = 0;
		powerWaited = 0;
	}

	private static void lookAsPlayer() {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.player != null && minecraft.getCameraEntity() != minecraft.player) {
			minecraft.setCameraEntity(minecraft.player);
		}
	}

	// What others ask

	public static boolean isInside() {
		return inside != null;
	}

	/** The mob that the player is inside of, or null. */
	public static @Nullable Mob mob() {
		MobDrive now = drive();
		return now == null ? null : now.mob();
	}

	/** If this game moves an entity. Asked for everything that ticks, and in a singleplayer world also by the server. */
	public static boolean drives(Entity entity) {
		PossessPayload.Inside now = inside;
		return now != null && entity.getId() == now.mob() && entity instanceof Mob && entity.level().isClientSide();
	}

	/** How long sneaking went on, from 0 to 1. */
	public static float sneaked(int ticks) {
		return Math.min(1, (float) sneaked / ticks);
	}

	/** If the attack is ready. */
	public static boolean canAttack() {
		return attackWait <= 0;
	}

	/** How much is left of the time until the right click works again, from 1 to 0. */
	public static float powerWait() {
		return powerWaited <= 0 ? 0 : (float) powerWait / powerWaited;
	}

	private static @Nullable MobDrive drive() {
		Minecraft minecraft = Minecraft.getInstance();

		if (inside == null || minecraft.level == null || !(minecraft.level.getEntity(inside.mob()) instanceof Mob mob)) {
			return null;
		}

		if (drive == null || drive.mob() != mob) {
			drive = new MobDrive(mob);
			// It must not go on to where the server had it before.
			mob.getInterpolation().cancel();
			mob.setDeltaMovement(Vec3.ZERO);
		}

		return drive;
	}

	// Moving

	private static MobDrive.Wish wish(LocalPlayer player, Mob mob) {
		Vec2 way = player.input.getMoveVector();
		boolean climbs = MobDrive.canClimb(mob) && isUseDown() && MobDrive.isBesideWall(mob);
		return new MobDrive.Wish(way.y, way.x, player.input.keyPresses.jump(), player.input.keyPresses.sprint() || player.isSprinting(), climbs, player.getYRot(), player.getXRot());
	}

	private static boolean isUseDown() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.screen == null && minecraft.options.keyUse.isDown();
	}

	/** Right before Minecraft uses what the AI of a mob wants. */
	public static void steer(Entity entity) {
		LocalPlayer player = Minecraft.getInstance().player;
		MobDrive now = drives(entity) ? drive() : null;

		if (now != null && player != null) {
			now.steer(wish(player, now.mob()));
		}
	}

	/** In place of Minecraft moving a mob. Gives false when Minecraft has to do it after all. */
	public static boolean glide(Entity entity) {
		LocalPlayer player = Minecraft.getInstance().player;
		MobDrive now = drives(entity) ? drive() : null;
		return now != null && player != null && now.glide(wish(player, now.mob()));
	}

	/** At the end of every tick, after the mob moved. */
	public static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		MobDrive now = drive();

		if (inside == null || player == null || now == null || minecraft.isPaused()) {
			return;
		}

		Mob mob = now.mob();

		// Also when the game got the mob again.
		if (minecraft.getCameraEntity() != mob) {
			minecraft.setCameraEntity(mob);
		}

		// Everything that this game does around the player has to happen around the mob.
		player.setPos(mob.position());
		player.setDeltaMovement(Vec3.ZERO);
		attackWait = Math.max(0, attackWait - 1);
		powerWait = Math.max(0, powerWait - 1);
		sneaked = player.input.keyPresses.shift() ? sneaked + 1 : 0;

		boolean climbs = MobDrive.canClimb(mob) && isUseDown() && MobDrive.isBesideWall(mob);
		PossessMovePayload next = new PossessMovePayload(number, mob.position(), player.getYRot(), player.getXRot(),
			new PossessMovePayload.Touch(mob.onGround(), mob.horizontalCollision, climbs, now.takeHop()));

		if (!next.equals(sent) || ++quiet >= QUIET_TICKS) {
			quiet = 0;
			sent = next;
			ClientPlayNetworking.send(next);
		}

		// Holding the button down is one click.
		if (useClicked && !useWasDown && !MobDrive.canClimb(mob)) {
			act(player, mob, true);
		}

		useClicked = false;
		useWasDown = minecraft.options.keyUse.isDown();
	}

	// Clicking

	/** Minecraft calls this again and again while the button is down. */
	public static void use() {
		useClicked = true;
	}

	public static void attack() {
		LocalPlayer player = Minecraft.getInstance().player;
		Mob mob = mob();

		if (player != null && mob != null) {
			act(player, mob, false);
		}
	}

	private static void act(LocalPlayer player, Mob mob, boolean power) {
		PowerKind kind = PowerKind.of(mob);
		boolean aims = power || kind != null && kind.isAttack();

		if (power ? kind == null : !aims && !PowerKind.canHit(mob)) {
			return;
		}

		Entity target = MobSight.target(mob, MobSight.look(player.getYRot(), player.getXRot()), aims ? MobSight.AIM_RANGE : MobSight.reach(mob));
		ClientPlayNetworking.send(new PossessActPayload(power, player.getYRot(), player.getXRot(), target == null ? PossessActPayload.NOBODY : target.getId()));
	}
}
