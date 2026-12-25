package com.forsakenblank.omen.bot.brain;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Gets a bot somewhere: asks {@link Paths} for a way and follows it, with everything on it such as steps, ladders, water, doors
 * and gaps. While there is no way yet, it goes straight on. {@link Footwork} turns the result into keys.
 */
final class Navigator {
	private static final int CHECK_EVERY = 20;
	/** Moving less than this between two checks is standing still. */
	private static final double PROGRESS = 0.6;
	private static final int ASK_EVERY = 12;
	/** When the last way did not get there, the next one probably does not either. */
	private static final int ASK_AGAIN = 40;
	/** So close that the straight way is tried first. */
	private static final double CLOSE = 7;
	/** How many steps of a way can be left out at once by going straight. */
	private static final int SHORTCUT = 7;
	private static final double AT_STEP = 0.4;
	/** A jump gets this far without sprinting. */
	private static final double WALKED_OVER = 2.5;
	/** How far from the middle it can come down behind a gap. */
	private static final double LANDED = 0.9;
	/** Further away from the way than this, it is not on it anymore. */
	private static final double LOST = 3;
	private static final int SIDESTEP = 8;
	/** With less air than this it goes up first, in ticks. */
	private static final int LITTLE_AIR = 80;

	private final Brain brain;
	private final ServerPlayer body;
	private @Nullable Vec3 goal;
	private @Nullable UUID about;
	private double closeEnough;
	private @Nullable Route route;
	/** The step of the way that it goes to now. */
	private int next;
	private boolean waiting;
	private long askedAt = -ASK_AGAIN;
	private boolean straight;

	private Vec3 way = Vec3.ZERO;
	private boolean jumps;
	private boolean dives;
	private boolean needsSpeed;
	private boolean mustWalk;

	private Vec3 checkedAt;
	private int stuckFor;
	private int sidestepFor;
	private Vec3 sidestep = Vec3.ZERO;

	Navigator(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
		this.checkedAt = this.body.position();
	}

	// Where to

	/**
	 * @param about       the one it goes to, or null for a place
	 * @param closeEnough how many blocks away it stops
	 */
	void goTo(Vec3 goal, @Nullable UUID about, double closeEnough) {
		if (!Objects.equals(this.about, about)) {
			this.route = null;
			this.stuckFor = 0;
			this.askedAt = -ASK_AGAIN;
		}

		this.goal = goal;
		this.about = about;
		this.closeEnough = closeEnough;
		this.straight = goal.distanceToSqr(this.body.position()) < CLOSE * CLOSE && this.stuckFor == 0 && Ground.isClear(this.body.level(), this.body.position(), goal);

		if (!this.straight && this.needsWay()) {
			this.waiting = true;
			this.askedAt = this.brain.now();
			this.brain.paths().ask(this.brain, goal, about);
		}

		if (this.route != null && !this.straight) {
			this.takeShortcut(this.route);
		}
	}

	void stop() {
		this.goal = null;
		this.about = null;
		this.route = null;
		this.straight = false;
		this.stuckFor = 0;
		this.checkedAt = this.body.position();
	}

	private boolean needsWay() {
		long since = this.brain.now() - this.askedAt;

		Route route = this.route;
		boolean flies = !this.body.onGround() && !this.body.isInWater() && !this.body.onClimbable();
		// While it falls or jumps over a gap, it does not know where it will be.
		boolean unsure = flies && (this.body.fallDistance > 2 || route != null && this.next < route.size() && route.isLeap(this.next));

		if (this.waiting || since < ASK_EVERY || unsure) {
			return false;
		}

		if (route == null) {
			return true;
		}

		if (this.next >= route.size()) {
			return since >= ASK_AGAIN || !route.goal().closerThan(this.goal, 2);
		}

		double moved = route.goal().distanceTo(this.goal);
		return moved > Math.max(1.5, this.goal.distanceTo(this.body.position()) * 0.2) && (route.reaches() || since >= ASK_AGAIN / 2)
			|| this.stuckFor > 0 || this.isLost(route);
	}

	private boolean isLost(Route route) {
		Vec3 place = route.place(this.next);
		Vec3 before = this.next == 0 ? place : route.place(this.next - 1);
		Vec3 me = this.body.position();
		return me.distanceToSqr(place) > LOST * LOST && me.distanceToSqr(before) > LOST * LOST || me.y < Math.min(place.y, before.y) - 1.5;
	}

	/** The answer of {@link Paths}. */
	void found(@Nullable Route route) {
		this.waiting = false;
		this.route = route;
		// It stands on the first step already.
		this.next = route == null ? 0 : Math.min(1, route.size() - 1);
	}

	/** If the last way that was found does not get there, and it is at its end. */
	boolean cannotGoOn() {
		return !this.straight && this.route != null && !this.route.reaches() && this.next >= this.route.size() - 1;
	}

	/** How many ticks it did not get any further, although it wanted to. */
	int stuckFor() {
		return this.stuckFor;
	}

	/** Goes straight to a later step when nothing is in between, so that it does not walk in corners. */
	private void takeShortcut(Route route) {
		if (!this.body.onGround() || this.next >= route.size()) {
			return;
		}

		int last = this.next;
		int height = route.steps().get(this.next).getY();

		while (last + 1 < route.size() && last - this.next < SHORTCUT && route.steps().get(last + 1).getY() == height && !route.isLeap(last + 1)) {
			last++;
		}

		for (int step = last; step > this.next; step--) {
			if (Ground.isClear(this.body.level(), this.body.position(), route.place(step))) {
				this.next = step;
				return;
			}
		}
	}

	// On the way

	/** The direction to go in now, of length 1 and without a height. Only counts when {@link #tick} gave true. */
	Vec3 way() {
		return this.way;
	}

	boolean jumps() {
		return this.jumps;
	}

	/** If it goes down in water. */
	boolean dives() {
		return this.dives;
	}

	/** If it has to sprint to get over a gap. */
	boolean needsSpeed() {
		return this.needsSpeed;
	}

	/** If it would jump too far when it sprints. */
	boolean mustWalk() {
		return this.mustWalk;
	}

	/** Works out the next move. Gives false when it is there or cannot go on, and then it should stand still. Call it once in every tick. */
	boolean tick() {
		this.way = Vec3.ZERO;
		this.jumps = false;
		this.dives = false;
		this.needsSpeed = false;
		this.mustWalk = false;

		if (this.goal == null) {
			return false;
		}

		Vec3 me = this.body.position();
		Vec3 left = this.goal.subtract(me);

		if (left.horizontalDistanceSqr() <= this.closeEnough * this.closeEnough && Math.abs(left.y) < 1.5) {
			this.stuckFor = 0;
			this.checkedAt = me;
			return false;
		}

		this.checkProgress(me);

		if (this.sidestepFor > 0) {
			this.sidestepFor--;
			this.way = this.sidestep;
			this.jumps = this.body.onGround();
			return Ground.isSafe(this.body, this.way, this.brain.deepestStep());
		}

		if (!this.straight && this.route != null && this.next < this.route.size()) {
			this.follow(this.route, me);

			if (this.next < this.route.size()) {
				return true;
			}
		}

		// At the end of a way that does not get there, going on would only make it run into a wall.
		if (!this.straight && this.route != null && !this.route.reaches()) {
			this.stuckFor = Math.max(this.stuckFor, 1);
			return false;
		}

		this.way = flat(left);
		this.jumps = this.body.horizontalCollision && this.body.onGround();
		return Ground.isSafe(this.body, this.way, this.brain.deepestStep());
	}

	private void checkProgress(Vec3 me) {
		if (this.brain.now() % CHECK_EVERY != 0) {
			return;
		}

		boolean stands = me.distanceToSqr(this.checkedAt) < PROGRESS * PROGRESS;
		this.checkedAt = me;
		this.stuckFor = stands ? this.stuckFor + CHECK_EVERY : 0;

		// A step to a side gets it around corners and out of a crowd.
		if (stands && this.stuckFor % (2 * CHECK_EVERY) == 0 && this.body.onGround()) {
			float yaw = this.body.getRandom().nextFloat() * Mth.TWO_PI;
			this.sidestep = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
			this.sidestepFor = SIDESTEP;
			this.route = null;
		}
	}

	private static Vec3 flat(Vec3 way) {
		double length = way.horizontalDistance();
		return length < 1.0E-4 ? Vec3.ZERO : new Vec3(way.x / length, 0, way.z / length);
	}

	private void follow(Route route, Vec3 me) {
		while (this.next < route.size() && this.isAt(route, me)) {
			this.next++;
		}

		if (this.next >= route.size()) {
			return;
		}

		Vec3 place = route.place(this.next);
		Vec3 left = place.subtract(me);
		this.way = flat(left);
		this.openDoors(route);

		if (this.body.isInWater()) {
			boolean up = left.y > -0.3 || this.body.getAirSupply() < LITTLE_AIR && this.body.isUnderWater();
			this.jumps = up;
			this.dives = !up;
			return;
		}

		if (this.body.onClimbable() && route.isVertical(this.next)) {
			// Holding the jump key climbs up, and letting go slides down.
			this.jumps = left.y > 0.05;

			// In the middle of the ladder it does not have to go anywhere.
			if (left.horizontalDistanceSqr() < 0.04) {
				this.way = Vec3.ZERO;
			}

			return;
		}

		if (route.isLeap(this.next)) {
			this.leap(route, me);
			return;
		}

		boolean stepUp = left.y > 0.6 && left.horizontalDistanceSqr() < 1.7;
		this.jumps = this.body.onClimbable() ? left.y > 0.05 : this.body.onGround() && (stepUp || this.body.horizontalCollision && left.y > -0.5);
	}

	/** Runs up to the edge first, in line with the other side. */
	private void leap(Route route, Vec3 me) {
		Vec3 from = route.place(this.next - 1);
		Vec3 over = route.place(this.next).subtract(from);
		Vec3 ahead = flat(over);
		Vec3 done = me.subtract(from);
		double along = done.dot(ahead);
		double off = Math.abs(done.x * ahead.z - done.z * ahead.x);
		this.needsSpeed = over.horizontalDistance() > WALKED_OVER;
		this.mustWalk = !this.needsSpeed;

		if (this.body.onGround() && along < 0.1 && off > 0.3) {
			this.way = flat(from.subtract(me));
			this.needsSpeed = false;
		} else {
			this.jumps = this.body.onGround() && along > 0.2 && along < 1;
		}
	}

	private boolean isAt(Route route, Vec3 me) {
		Vec3 place = route.place(this.next);
		double x = place.x - me.x;
		double z = place.z - me.z;
		double up = place.y - me.y;

		if (route.isVertical(this.next)) {
			return x * x + z * z < 1 && (route.place(this.next - 1).y < place.y ? up < 0.1 : up > -0.3);
		}

		if (Math.abs(up) > 1.1 || up > 0.6 && !this.body.isInWater()) {
			return false;
		}

		if (route.isLeap(this.next)) {
			return this.body.onGround() && x * x + z * z < LANDED * LANDED;
		}

		boolean leapsNext = this.next + 1 < route.size() && route.isLeap(this.next + 1);

		if (x * x + z * z < AT_STEP * AT_STEP) {
			// In front of a gap it has to stand on the ground.
			return !leapsNext || this.body.onGround();
		}

		if (this.next == 0 || this.next + 1 >= route.size() || leapsNext) {
			return false;
		}

		// It went past it already.
		Vec3 before = route.place(this.next - 1);
		return x * x + z * z < 1.5 && (place.x - before.x) * -x + (place.z - before.z) * -z > 0;
	}

	/** Doors that a hand can open, where it is and where it goes. */
	private void openDoors(Route route) {
		if (!this.open(this.body.blockPosition())) {
			BlockPos step = route.steps().get(this.next);

			if (step.closerToCenterThan(this.body.position(), 2)) {
				this.open(step);
			}
		}
	}

	private boolean open(BlockPos pos) {
		BlockState state = this.body.level().getBlockState(pos);

		if (!(state.getBlock() instanceof DoorBlock door) || !door.type().canOpenByHand() || state.getValue(DoorBlock.OPEN)) {
			return false;
		}

		door.setOpen(this.body, this.body.level(), state, pos, true);
		return true;
	}
}
