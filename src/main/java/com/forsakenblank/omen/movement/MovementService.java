package com.forsakenblank.omen.movement;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.net.LetGoPayload;
import com.forsakenblank.omen.net.MovePayload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * The server's side of moving with Omen. Jumps, dashes, climbing and walking on water happen on the player's own game right
 * away, so they feel the same with any ping. That game tells the server about each one, in order with its movement, and the
 * server decides if it was allowed. When it was not, the player is put back.
 *
 * <p>Minecraft's own checks against flying and speed stay on, and are only wider for what Omen allowed, for as long as that
 * can take. {@link #cause} tells everything else that looks at how players move, such as cheat flags, what Omen did.
 */
public final class MovementService {
	private static final int MILLISECONDS_PER_TICK = 50;
	/** How long after the end of a movement it still counts as the cause. */
	private static final int AFTERWARDS = 20;
	/** A teleport counts until the player's game had time to follow. */
	private static final int AFTER_TELEPORT = 60;
	/** How long the way down may take, on top of twice the way up. */
	private static final int WAY_DOWN = 60;
	/** Blocks that are always allowed around the way of a jump or dash. The same as Minecraft allows in one tick. */
	private static final double SPARE_DISTANCE = 10;
	/** How long small differences in how both sides bump into walls are fine after a jump or dash. */
	private static final int BUMP_TICKS = 10;
	/** How far below a player there has to be something when they say that they stand on the ground. */
	private static final double GROUND_DISTANCE = 0.5;
	/** How far away a wall may be to climb it. The player is a bit further already than the server knows. */
	private static final double WALL_DISTANCE = 0.5;
	/** Ticks of climbing that are forgiven before the server ends it. */
	private static final int CLIMB_SPARE = 2;

	private final OmenServer omen;
	private final Map<UUID, Moves> players = new HashMap<>();

	public MovementService(OmenServer omen) {
		this.omen = omen;
	}

	/** What one player did since they were on the ground, and what Omen allows them because of it. */
	private static final class Moves {
		private int lastMove;
		private int jumps;
		private int dashes;
		/** Ticks of climbing. */
		private int climbed;
		private boolean onWall;
		private boolean onFluid;
		private double y;

		private @Nullable MoveCause cause;
		private long causeUntil;
		/** Until when, from where and how far a jump or dash can carry them. */
		private long carriedUntil;
		private Vec3 carriedFrom = Vec3.ZERO;
		private double carriedDistance;
		private long floatsUntil;

		private void causedBy(MoveCause cause, long until) {
			this.cause = cause;
			this.causeUntil = until;
		}
	}

	private Moves of(ServerPlayer player) {
		return this.players.computeIfAbsent(player.getUUID(), id -> new Moves());
	}

	private long now() {
		return this.omen.scheduler.now();
	}

	// For everything that judges how players move

	/**
	 * What Omen did that explains how a player moves right now, or null when Omen has nothing to do with it. Anything that
	 * looks for impossible movement has to ask this first.
	 */
	public @Nullable MoveCause cause(ServerPlayer player) {
		Moves moves = this.players.get(player.getUUID());
		return moves == null || this.now() > moves.causeUntil ? null : moves.cause;
	}

	/** If a jump or dash of Omen can have carried a player to this place. */
	public boolean canHaveReached(ServerPlayer player, Vec3 place) {
		Moves moves = this.players.get(player.getUUID());
		return moves != null && this.now() <= moves.carriedUntil && moves.carriedFrom.closerThan(place, moves.carriedDistance);
	}

	/** If Omen keeps a player in the air right now. */
	public boolean canFloat(ServerPlayer player) {
		Moves moves = this.players.get(player.getUUID());
		return moves != null && (this.isClimbing(player, moves) || this.now() <= moves.floatsUntil);
	}

	// What the traits ask

	public int jumps(ServerPlayer player) {
		return this.of(player).jumps;
	}

	public int dashes(ServerPlayer player) {
		return this.of(player).dashes;
	}

	/** If the player holds on to a wall right now. */
	public boolean isOnWall(ServerPlayer player) {
		Moves moves = this.players.get(player.getUUID());
		return moves != null && moves.onWall;
	}

	/** If the player stands on water or lava right now. */
	public boolean isOnFluid(ServerPlayer player) {
		Moves moves = this.players.get(player.getUUID());
		return moves != null && moves.onFluid;
	}

	/** The last movement of a player that was checked. */
	public int lastMove(ServerPlayer player) {
		Moves moves = this.players.get(player.getUUID());
		return moves == null ? 0 : moves.lastMove;
	}

	public void requireFree(ServerPlayer player) throws RefusedException {
		require(MovePhysics.isFree(player));
	}

	public void requireOnFoot(ServerPlayer player) throws RefusedException {
		require(MovePhysics.isOnFoot(player));
	}

	private static void require(boolean possible) throws RefusedException {
		if (!possible) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}
	}

	/** Refuses when there is no wall, or when the climbing time is used up. */
	public void requireClimb(ServerPlayer player, long time) throws RefusedException {
		this.requireFree(player);

		if (!MovePhysics.isBesideWall(player, WALL_DISTANCE)) {
			throw new RefusedException(Text.tr("move.no_wall", "There is no wall to climb."));
		}

		if (isUsedUp(this.of(player), time, 0)) {
			throw new RefusedException(Text.tr("move.climbed_enough", "You have to touch the ground before you can climb again."));
		}
	}

	private static boolean isUsedUp(Moves moves, long time, int spare) {
		return time > 0 && moves.climbed >= ticks(time) + spare;
	}

	/** Climbing time in ticks. */
	public static int ticks(long milliseconds) {
		return (int) Math.max(1, milliseconds / MILLISECONDS_PER_TICK);
	}

	/** An allowed jump in the air. */
	public void jumped(ServerPlayer player, Vec3 speed) {
		this.of(player).jumps++;
		this.carry(player, MoveCause.DOUBLE_JUMP, speed);
		// Otherwise the server thinks the player falls, and burns them on lava far below.
		player.setDeltaMovement(speed);
	}

	public void dashed(ServerPlayer player, Vec3 speed) {
		this.of(player).dashes++;
		this.carry(player, MoveCause.DASH, speed);
		// Not the way forward. The server would touch everything there, even when the player ends up somewhere else.
		player.setDeltaMovement(0, speed.y, 0);
	}

	private void carry(ServerPlayer player, MoveCause cause, Vec3 speed) {
		Moves moves = this.of(player);
		MovePhysics.Rise rise = MovePhysics.rise(player, speed.y, speed.horizontalDistance());
		moves.onWall = false;
		// The speed of a dash goes on after a jump.
		double before = this.now() <= moves.carriedUntil ? moves.carriedDistance : 0;
		moves.carriedDistance = Math.max(before, rise.distance() + SPARE_DISTANCE);
		moves.carriedFrom = player.position();
		moves.carriedUntil = this.now() + 2L * rise.ticks() + WAY_DOWN;
		moves.floatsUntil = this.now() + rise.ticks() + AFTERWARDS;
		moves.causedBy(cause, moves.carriedUntil);
		player.resetFallDistance();
		player.applyPostImpulseGraceTime(BUMP_TICKS);
	}

	public void grabbed(ServerPlayer player) {
		Moves moves = this.of(player);
		moves.onWall = true;
		moves.y = player.getY();
		moves.causedBy(MoveCause.WALL_CLIMB, this.now() + AFTERWARDS);
	}

	/** Makes the player's own game let go of a wall and sink into water. */
	public void letGo(ServerPlayer player) {
		Moves moves = this.of(player);
		moves.onWall = false;
		moves.onFluid = false;

		if (this.omen.handshake.hasOmen(player.getUUID())) {
			ServerPlayNetworking.send(player, LetGoPayload.INSTANCE);
		}
	}

	/** The sound and smoke of a jump or dash. The player's own game already made them for the player. */
	public static void puff(ServerPlayer player, SoundEvent sound, float pitch) {
		ServerLevel level = player.level();
		level.playSound(player, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, MoveEffects.VOLUME, pitch);

		for (ServerPlayer viewer : level.players()) {
			if (viewer != player) {
				level.sendParticles(viewer, ParticleTypes.SMOKE, false, false, player.getX(), player.getY() + MoveEffects.HEIGHT, player.getZ(),
					MoveEffects.SMOKE, MoveEffects.SPREAD, MoveEffects.HEIGHT, MoveEffects.SPREAD, MoveEffects.SPEED);
			}
		}
	}

	/** Puts a player somewhere else in the same world. They keep looking the same way. */
	public void teleport(ServerPlayer player, Vec3 place, boolean keepSpeed) {
		if (player.isSleeping()) {
			player.stopSleepInBed(true, true);
		}

		player.stopRiding();
		player.connection.teleport(new PositionMoveRotation(place, Vec3.ZERO, 0, 0), keepSpeed ? Relative.union(Relative.DELTA, Relative.ROTATION) : Relative.ROTATION);
		player.connection.resetPosition();
		this.teleported(player);
	}

	/** Puts a player anywhere, also in another world, and lets them look a certain way. */
	public void teleport(ServerPlayer player, ServerLevel level, Vec3 place, float yaw, float pitch) {
		player.stopRiding();
		player.teleportTo(level, place.x, place.y, place.z, Set.of(), yaw, pitch, true);
		player.setDeltaMovement(Vec3.ZERO);
		this.teleported(player);
	}

	private void teleported(ServerPlayer player) {
		player.connection.resetFlyingTicks();
		player.resetFallDistance();
		Moves moves = this.of(player);
		moves.onFluid = false;

		if (moves.onWall) {
			this.letGo(player);
		}

		moves.causedBy(MoveCause.TELEPORT, this.now() + AFTER_TELEPORT);
	}

	// What players send

	/** A player's game did something. Comes in order with where the player is. */
	public void received(ServerPlayer player, MovePayload move, boolean tooFast) {
		Moves moves = this.of(player);
		moves.lastMove = move.id();

		if (move.kind() == MovePayload.Kind.LET_GO) {
			moves.onWall = false;
			return;
		}

		if (MovePhysics.isSettled(player)) {
			this.settled(player, moves);
		}

		try {
			if (tooFast) {
				throw new RefusedException(Text.tr("move.too_fast", "That was too fast."));
			}

			this.allow(player, move.kind());
		} catch (RefusedException e) {
			player.displayClientMessage(Text.bad(e.reason()), true);
			this.undo(player, move.kind());
		}

		// Also when it was refused, because the player's game waits for the number.
		this.omen.sync.activityChanged(player);
	}

	private void allow(ServerPlayer player, MovePayload.Kind kind) throws RefusedException {
		switch (kind) {
			case JUMP -> this.omen.features.trigger(player, Features.DOUBLE_JUMP);
			case DASH -> this.omen.features.trigger(player, Features.DASH);
			case STEP_ON_FLUID -> this.omen.features.trigger(player, Features.WATER_WALKER);
			case CLIMB -> {
				// Holding on again before landing belongs to the same use, so it costs nothing.
				if (this.omen.features.isInUse(player, Features.WALL_CLIMB)) {
					this.requireClimb(player, this.climbTime(player));
					this.grabbed(player);
				} else {
					this.omen.features.trigger(player, Features.WALL_CLIMB);
				}
			}
			case LET_GO -> {
			}
		}
	}

	/** The player's game already did what the server refuses. */
	private void undo(ServerPlayer player, MovePayload.Kind kind) {
		if (kind == MovePayload.Kind.CLIMB || kind == MovePayload.Kind.STEP_ON_FLUID) {
			this.letGo(player);
		} else if (player.isAlive() && !player.isPassenger() && !player.isSleeping()) {
			player.connection.teleport(new PositionMoveRotation(player.position(), Vec3.ZERO, 0, 0), Relative.ROTATION);
		}
	}

	/**
	 * A player moved, and Minecraft is done with it.
	 *
	 * @param onGround   if their game says that they stand on something
	 * @param teleported if the place was ignored, because they are still being teleported
	 */
	public void moved(ServerPlayer player, boolean onGround, boolean teleported) {
		Moves moves = this.players.get(player.getUUID());

		// Most players use nothing of this.
		if (moves == null) {
			return;
		}

		boolean onFluid = onGround && this.omen.features.isInUse(player, Features.WATER_WALKER) && FluidSurface.under(player) != null;
		moves.onFluid = onFluid;

		if (onFluid) {
			moves.causedBy(MoveCause.WATER_WALKER, this.now() + AFTERWARDS);
		}

		if (this.isClimbing(player, moves) && !teleported) {
			this.climb(player, moves);
		}

		moves.y = player.getY();
		boolean settled = MovePhysics.isSettled(player);

		if (settled || !MovePhysics.isOnFoot(player) || onGround && !onFluid && (teleported || this.isOnSomething(player, moves))) {
			this.omen.features.finish(player, Features.WATER_WALKER);
		}

		if (settled || onGround && (onFluid || teleported || this.isOnSomething(player, moves))) {
			this.settled(player, moves);
		}
	}

	/** What the player's game says about the ground is only looked up when it gives something back. */
	private boolean isOnSomething(ServerPlayer player, Moves moves) {
		boolean matters = moves.jumps > 0 || moves.dashes > 0 || moves.climbed > 0 || this.isUsingAnything(player);
		return matters && !player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -GROUND_DISTANCE, 0));
	}

	private boolean isUsingAnything(ServerPlayer player) {
		return Features.MOVEMENT.stream().anyMatch(trait -> this.omen.features.isInUse(player, trait));
	}

	/** The player is back on the ground, or on something else that ends jumps, dashes and climbing. */
	private void settled(ServerPlayer player, Moves moves) {
		moves.jumps = 0;
		moves.dashes = 0;
		moves.climbed = 0;
		moves.onWall = false;

		// A dash still slides over the ground for a moment.
		moves.carriedUntil = Math.min(moves.carriedUntil, this.now() + AFTERWARDS);
		moves.floatsUntil = Math.min(moves.floatsUntil, this.now());

		if (moves.cause != MoveCause.TELEPORT) {
			moves.causeUntil = Math.min(moves.causeUntil, this.now() + AFTERWARDS);
		}

		for (Trait trait : List.of(Features.DOUBLE_JUMP, Features.DASH, Features.WALL_CLIMB)) {
			this.omen.features.finish(player, trait);
		}
	}

	private boolean isClimbing(ServerPlayer player, Moves moves) {
		return moves.onWall && this.omen.features.isInUse(player, Features.WALL_CLIMB);
	}

	private long climbTime(ServerPlayer player) {
		int level = this.omen.features.traitLevel(player, Features.WALL_CLIMB);
		return level == 0 ? 0 : this.omen.settings.get(Features.WALL_CLIMB.time(level), player.getUUID());
	}

	/** Counts what the player's game sends and not the time, so that a slow connection costs nothing. Going faster than allowed counts as more time. */
	private void climb(ServerPlayer player, Moves moves) {
		moves.climbed += Math.max(1, (int) Math.ceil((player.getY() - moves.y) / MovePhysics.CLIMB_SPEED - 0.1));
		moves.causedBy(MoveCause.WALL_CLIMB, this.now() + AFTERWARDS);
		player.resetFallDistance();

		if (isUsedUp(moves, this.climbTime(player), CLIMB_SPARE)) {
			this.letGo(player);
		}
	}

	public void tick() {
		this.players.forEach((id, moves) -> {
			if (!moves.onWall) {
				return;
			}

			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(id);

			if (player != null && this.isClimbing(player, moves)) {
				// Someone who hangs still sends nothing. The server must not think that they fall.
				player.setDeltaMovement(Vec3.ZERO);
				moves.causeUntil = this.now() + AFTERWARDS;
			}
		});
	}

	/** The player has a new body, which starts from nothing. */
	public void respawned(ServerPlayer player) {
		Moves before = this.players.remove(player.getUUID());

		if (before != null) {
			this.of(player).lastMove = before.lastMove;
		}
	}

	public void forget(UUID player) {
		this.players.remove(player);
	}
}
