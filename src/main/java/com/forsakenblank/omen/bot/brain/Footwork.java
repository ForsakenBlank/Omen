package com.forsakenblank.omen.bot.brain;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Decides where a bot goes and looks, and presses the keys for it. For longer ways it uses {@link Navigator}. */
final class Footwork {
	/** So close, it steps around someone instead of walking to them. */
	private static final double DUEL = 5.5;
	private static final double STILL_DUEL = 7.5;
	private static final double SAME_HEIGHT = 2.6;
	/** How much further out every ring around a target is, see {@link Squad}. */
	private static final double RING = 2.1;
	/** How far from the middle of someone it stands, for a normal player and a sword. */
	private static final double PRESSING = 2.1;
	private static final double AT_REACH = 2.85;
	private static final double OUT_OF_REACH = 3.75;
	private static final double WHILE_EATING = 7;
	private static final double TOO_CLOSE = 1.3;
	/** For how long it still knows where someone is that it cannot see, in ticks. */
	private static final int HEARS = 50;
	private static final double HEARS_FROM = 14;
	private static final double COVERS = 1.7;
	/** With a raised shield, players are slow. */
	private static final double COVERED_PACE = 0.3;
	/** Minecraft counts down from 10 when someone was hurt. */
	private static final int JUST_HURT = 9;

	/** Bots stand around their leader in circles, with this distance from the next one. */
	private static final double FIRST_CIRCLE = 2.6;
	private static final double SPACE = 0.95;
	private static final double GOLDEN_ANGLE = 2.39996;
	private static final double NEW_SPOT = 2.5;
	private static final double RESTS = 1.2;
	/** So far from its spot it starts walking again. */
	private static final double FOLLOWS = 3.5;
	/** The same for a spot that it was told to stand on. */
	private static final double EXACT = 0.5;
	private static final double LEAVES_EXACT = 0.9;
	private static final double NEW_EXACT = 0.4;
	private static final double RUNS = 6;
	private static final double SAME_WAY = 12;
	private static final double TOO_FAR = 40;
	/** After this it stays where it is when that is near its leader, and after the other one it gets there at once. In ticks. */
	private static final int GIVES_UP = 40;
	private static final int STUCK = 100;
	private static final double STUCK_FROM = 6;
	private static final double WAITS_BELOW = 12;
	/** How far down it looks for ground below a leader who flies. */
	private static final int DEEPEST = 64;

	private enum Way {
		STAND,
		FOLLOW,
		CHASE,
		DUEL,
		RETREAT,
		COVER,
		/** Runs from something that is about to explode, or that burns. */
		FLEE,
		/** Goes to someone of its side who is hurt, see {@link Medic}. */
		HELP
	}

	private final Brain brain;
	private final ServerPlayer body;
	private Way way = Way.STAND;
	private int strafe;
	private int strafeFor;
	/** Until when it cannot sprint, because it just hit someone while sprinting. */
	private long walksUntil;
	private @Nullable Vec3 spot;
	private Vec3 spotFor = Vec3.ZERO;
	private boolean rests;
	/** Where it looks while it stands, or not a number for wherever it likes. */
	private float facing = Float.NaN;
	private @Nullable Vec3 refuge;
	private int glanceFor;
	private float glanceYaw;
	private float glancePitch;
	private float errorYaw;
	private float errorPitch;
	private int errorFor;
	/** For how long it cannot get to its leader, in ticks. */
	private int lostFor;
	private long thoughtAt;
	private boolean hurt;

	Footwork(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	/** How long its leader has been out of reach, in ticks. */
	int lostFor() {
		return this.lostFor;
	}

	boolean isFighting() {
		return this.way == Way.DUEL || this.way == Way.CHASE || this.way == Way.COVER;
	}

	boolean isInDuel() {
		return this.way == Way.DUEL;
	}

	// Thinking

	void think() {
		int since = (int) Math.min(100, this.brain.now() - this.thoughtAt);
		this.thoughtAt = this.brain.now();
		LivingEntity target = this.brain.focus.target();
		LivingEntity leader = this.brain.cause.leader();

		if (leader != null && (leader.level() != this.body.level() || !this.body.closerThan(leader, target == null ? TOO_FAR : Focus.LEASH))) {
			this.lostFor = this.comeTo(leader) ? 0 : this.lostFor + since;
			this.stand();
			return;
		}

		this.lostFor = 0;
		Vec3 safe = this.brain.caution.refuge();

		if (safe != null) {
			this.refuge = null;
			this.way = Way.FLEE;
			this.brain.navigator.goTo(safe, null, 0.8);
		} else if (this.help()) {
			this.refuge = null;
		} else if (target == null) {
			this.refuge = null;
			this.follow(leader);
		} else if (this.brain.belt.retreats()) {
			this.retreat(target);
		} else {
			this.refuge = null;
			this.fight(target);
		}
	}

	/** Gives false when nobody else needs its potions. */
	private boolean help() {
		Medic medic = this.brain.medic;
		LivingEntity patient = medic == null || this.brain.belt.isHealing() ? null : medic.patient();

		if (patient == null || patient == this.body) {
			return false;
		}

		this.way = Way.HELP;
		this.brain.navigator.goTo(patient.position(), patient.getUUID(), medic.closeEnough());
		return true;
	}

	private void stand() {
		this.way = Way.STAND;
		this.brain.navigator.stop();
	}

	private void fight(LivingEntity target) {
		boolean sees = this.brain.senses.sees();

		if (this.brain.belt.isEating()) {
			// Steps back while someone is close, and otherwise takes its time.
			this.stand();
			this.way = sees ? Way.DUEL : Way.STAND;
			return;
		}

		Brain covered = this.brain.part.covers;
		double close = this.way == Way.DUEL ? STILL_DUEL : DUEL;

		if (covered != null && covered.body.level() == this.body.level() && !this.body.closerThan(target, 3.5)) {
			Vec3 between = target.position().subtract(covered.body.position()).horizontal().normalize().scale(COVERS);
			this.way = Way.COVER;
			this.brain.navigator.goTo(covered.body.position().add(between), covered.body.getUUID(), 0.8);
			return;
		}

		if (sees && this.body.closerThan(target, close + this.brain.part.ring * RING, SAME_HEIGHT)) {
			this.way = Way.DUEL;
			this.brain.navigator.stop();
			return;
		}

		LivingEntity leader = this.brain.cause.leader();

		// Somewhere on the way it got stuck. Someone who only waits below its target is fine.
		if (leader != null && this.brain.navigator.stuckFor() >= STUCK && !this.body.closerThan(target, WAITS_BELOW) && !this.body.closerThan(leader, STUCK_FROM) && this.comeTo(leader)) {
			this.stand();
			return;
		}

		boolean knows = sees || this.brain.senses.unseenFor() < HEARS || this.body.closerThan(target, HEARS_FROM);
		this.way = Way.CHASE;
		this.brain.navigator.goTo(knows ? target.position() : this.brain.senses.seenPlace(), target.getUUID(), sees ? 1.5 : 0.6);
	}

	private void retreat(LivingEntity from) {
		this.way = Way.RETREAT;

		if (this.refuge == null || this.body.position().closerThan(this.refuge, 2) && this.body.closerThan(from, 9)) {
			this.refuge = this.findRefuge(from.position(), 15, this.brain.cause.leader() != from);
		}

		if (this.refuge != null) {
			this.brain.navigator.goTo(this.refuge, null, 1);
		} else {
			this.brain.navigator.stop();
		}
	}

	/**
	 * Finds a place away from something. Null when there is none.
	 *
	 * @param home if it would rather be near its leader, when that is not the wrong way
	 */
	@Nullable Vec3 findRefuge(Vec3 from, int distance, boolean home) {
		Vec3 me = this.body.position();
		Vec3 away = me.subtract(from).horizontal();
		double angle = away.lengthSqr() < 0.01 ? this.body.getRandom().nextDouble() * Mth.TWO_PI : Mth.atan2(away.z, away.x);
		LivingEntity leader = this.brain.cause.leader();

		if (leader != null && home) {
			Vec3 back = leader.position().subtract(me).horizontal();

			// Between its own people is the best place, as long as nobody stands in the way.
			if (back.lengthSqr() > 16 && back.normalize().dot(away.normalize()) > 0.2) {
				angle = Mth.atan2(back.z, back.x);
			}
		}

		for (int turn = 0; turn < 7; turn++) {
			// To the front first, then more and more to both sides.
			double tried = angle + (turn % 2 == 0 ? 1 : -1) * ((turn + 1) / 2) * 0.55;
			Vec3 found = Ground.find(this.body.level(), me.x + Math.cos(tried) * distance, me.y, me.z + Math.sin(tried) * distance, 5, 7);

			if (found != null) {
				return found;
			}
		}

		return null;
	}

	private void follow(@Nullable LivingEntity leader) {
		Vec3 centre = leader == null ? this.brain.cause.post() : leader.position();
		Vec3 exact = leader == null ? null : this.brain.cause.spot();
		this.facing = exact == null ? Float.NaN : leader.getYRot();

		if (leader == null) {
			// Only goes back when a fight led it away.
			this.spot = centre;
		} else if (exact != null) {
			if (this.spot == null || !exact.closerThan(this.spotFor, NEW_EXACT)) {
				this.spotFor = exact;
				Vec3 found = Ground.find(leader.level(), exact.x, exact.y, exact.z, 3, 4);
				this.spot = found == null ? centre : found;
			}
		} else if (this.spot == null || !centre.closerThan(this.spotFor, NEW_SPOT)) {
			this.spotFor = centre;
			this.spot = this.findSpot(leader);
		}

		if (Ground.isHot(this.body)) {
			// Someone set the place on fire.
			Vec3 cooler = BrainService.findPlace(this.body.level(), this.body.position(), 2, 6);
			this.spot = cooler == null ? this.spot : cooler;
			this.rests = false;
		}

		double away = this.body.position().distanceTo(this.spot);
		double settles = exact == null ? RESTS : EXACT;
		this.rests = away < (this.rests ? exact == null ? FOLLOWS : LEAVES_EXACT : settles) && Math.abs(this.spot.y - this.body.getY()) < 3;

		if (this.rests) {
			this.stand();
			return;
		}

		this.way = Way.FOLLOW;
		// From further away all of them go to the same place, so that they can share the way there.
		this.brain.navigator.goTo(leader != null && away > SAME_WAY ? centre : this.spot, leader == null ? null : leader.getUUID(), settles - 0.3);

		if (leader == null || this.brain.navigator.stuckFor() < GIVES_UP) {
			return;
		}

		if (this.body.closerThan(leader, STUCK_FROM)) {
			// Close enough. Its own place cannot be reached.
			this.spot = this.body.position();
		} else if (this.brain.navigator.stuckFor() >= STUCK) {
			this.comeTo(leader);
		}
	}

	/** Everyone has a place of their own around the leader, so that they do not stand in one line or on top of each other. */
	private Vec3 findSpot(LivingEntity leader) {
		int place = this.brain.squad().placeOf(this.brain);
		double angle = place * GOLDEN_ANGLE;
		double distance = FIRST_CIRCLE + SPACE * Math.sqrt(place * 2);
		Vec3 found = Ground.find(leader.level(), leader.getX() + Math.cos(angle) * distance, leader.getY(), leader.getZ() + Math.sin(angle) * distance, 2, 3);
		return found == null ? leader.position() : found;
	}

	/** Gets to its leader at once. Gives false when there is no place for it there. */
	private boolean comeTo(LivingEntity leader) {
		RandomSource random = this.body.getRandom();
		Vec3 centre = leader.position();
		Vec3 place = null;

		for (int tries = 0; tries < 12 && place == null; tries++) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			double distance = tries < 8 ? 2.5 + random.nextDouble() * 3 : 1;
			// Someone who flies is followed on the ground below.
			Vec3 found = Ground.find(leader.level(), centre.x + Math.cos(angle) * distance, centre.y, centre.z + Math.sin(angle) * distance, 2, leader.onGround() ? 4 : DEEPEST, true);

			if (found != null && (!leader.onGround() || Ground.isVisible(leader.level(), leader.getEyePosition(), found.add(0, 1, 0)))) {
				place = found;
			}
		}

		if (place == null && leader.onGround()) {
			place = centre;
		}

		if (place == null) {
			return false;
		}

		this.brain.teleport((ServerLevel) leader.level(), place);
		this.spot = null;
		return true;
	}

	// Moving

	/** Right after it hit someone. Whoever sprints stops for that, and most need a moment until they sprint again. */
	void afterHit(boolean sprinted) {
		if (sprinted && !this.brain.knows(Trick.SPRINT_RESET)) {
			this.walksUntil = this.brain.now() + 8 + this.body.getRandom().nextInt(10);
		}
	}

	void tick() {
		LivingEntity target = this.brain.focus.target();

		if (target == null && this.isFighting()) {
			this.stand();
		}

		Vec3 aside = this.brain.caution.aside();

		if (aside != null && this.way != Way.FLEE) {
			this.turn(yawOf(aside), 0);
			this.press(aside, false, false, true);
			return;
		}

		switch (this.way) {
			case STAND -> {
				if (Float.isNaN(this.facing) || target != null) {
					this.glance();
				} else {
					this.turn(this.facing, 0);
				}

				this.press(Vec3.ZERO, false, false, false);
			}
			case DUEL -> this.duel(target);
			default -> this.travel(target);
		}
	}

	private void travel(@Nullable LivingEntity target) {
		boolean moves = this.brain.navigator.tick();
		Vec3 direction = moves ? this.brain.navigator.way() : Vec3.ZERO;
		// A shield only helps against what comes from the front.
		boolean covers = target != null && this.brain.caution.covers() && this.brain.belt.isBlocking();
		boolean watches = covers || target != null && this.way != Way.RETREAT && this.way != Way.FLEE && this.brain.senses.sees() && this.body.closerThan(target, 9);

		if (!covers && moves && this.way == Way.CHASE && !this.brain.navigator.needsSpeed()) {
			direction = this.brain.caution.weave(direction);
		}

		if (watches || !moves && target != null && this.brain.senses.sees()) {
			this.watch(target);
		} else if (direction != Vec3.ZERO) {
			this.turn(yawOf(direction), 0);
		} else {
			this.glance();
		}

		boolean runs = !this.brain.navigator.mustWalk()
			&& (this.way != Way.FOLLOW || this.spot == null || !this.body.position().closerThan(this.spot, RUNS) || this.brain.navigator.needsSpeed());
		boolean jumps = this.brain.navigator.jumps() || moves && runs && !covers && this.canBound(direction);
		this.press(covers ? direction.scale(COVERED_PACE) : direction, jumps, this.brain.navigator.dives(), runs);
	}

	/** Players are faster when they jump while they sprint. Only where it goes straight on for a while. */
	private boolean canBound(Vec3 direction) {
		if (!this.body.onGround() || !this.body.isSprinting() || this.body.isInWater() || this.body.horizontalCollision || this.brain.navigator.needsSpeed()) {
			return false;
		}

		LivingEntity target = this.brain.focus.target();
		boolean far = target != null && this.way == Way.CHASE ? !this.body.closerThan(target, 8) : this.way == Way.RETREAT || this.spot != null && !this.body.position().closerThan(this.spot, 12);
		return far && Ground.isClear(this.body.level(), this.body.position(), this.body.position().add(direction.scale(4)));
	}

	/** Steps around someone who is close: keeps the right distance, moves to the sides, and leaves room for the others. */
	private void duel(LivingEntity target) {
		this.watch(target);
		Vec3 way = this.brain.senses.place().subtract(this.body.position()).horizontal();
		double distance = way.length();
		Vec3 ahead = distance < 0.05 ? Vec3.directionFromRotation(0, this.body.getYRot()) : way.scale(1 / distance);
		Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
		double push = Mth.clamp((distance - this.bestDistance(target)) / 0.5, -1, 1);

		if (Math.abs(push) < 0.3) {
			push = 0;
		}

		double side = this.sideways(target, distance);
		Vec3 wanted = ahead.scale(push).add(left.scale(side)).add(this.apart());
		double length = wanted.length();
		boolean jumps = this.brain.swordplay.jumps();

		if (length < 0.25) {
			this.press(Vec3.ZERO, jumps, false, false);
			return;
		}

		Vec3 direction = wanted.scale(1 / length);

		if (!Ground.isSafe(this.body, direction, this.brain.deepestStep())) {
			// The other way around, then only straight, and otherwise it stays.
			this.strafe = -this.strafe;
			direction = Math.abs(push) > 0.1 && Ground.isSafe(this.body, ahead.scale(Math.signum(push)), this.brain.deepestStep()) ? ahead.scale(Math.signum(push)) : Vec3.ZERO;
		}

		boolean dives = this.body.isInWater() && target.getY() < this.body.getY() - 1 && this.body.getAirSupply() > 80;
		this.press(direction, jumps || this.body.horizontalCollision && this.body.onGround(), dives, push > 0 || this.brain.swordplay.wantsToPush());
	}

	/**
	 * Stays this far away from someone and moves to the sides, without looking anywhere by itself.
	 *
	 * @param pace 1 for as fast as it can
	 */
	void hover(LivingEntity target, double wanted, double pace) {
		Vec3 way = this.brain.senses.place().subtract(this.body.position()).horizontal();
		double distance = way.length();
		Vec3 ahead = distance < 0.05 ? Vec3.directionFromRotation(0, this.body.getYRot()) : way.scale(1 / distance);
		Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
		double push = Mth.clamp((distance - wanted) / 2, -1, 1);
		push = Math.abs(push) < 0.4 ? 0 : push;
		Vec3 direction = ahead.scale(push).add(left.scale(this.sideways(target, distance))).add(this.apart());

		if (direction.lengthSqr() < 0.06) {
			this.press(Vec3.ZERO, false, false, false);
			return;
		}

		direction = direction.normalize();

		if (!Ground.isSafe(this.body, direction, this.brain.deepestStep())) {
			this.strafe = -this.strafe;
			direction = push != 0 && Ground.isSafe(this.body, ahead.scale(Math.signum(push)), this.brain.deepestStep()) ? ahead.scale(Math.signum(push)) : Vec3.ZERO;
		}

		this.press(direction.scale(pace), this.body.horizontalCollision && this.body.onGround(), false, pace >= 1 && push > 0);
	}

	/** Measured from the middle of both. */
	private double bestDistance(LivingEntity target) {
		double wider = target.getBbWidth() / 2 - 0.3;

		if (this.brain.belt.isEating()) {
			return WHILE_EATING;
		}

		if (this.brain.part.ring > 0) {
			return AT_REACH + this.brain.part.ring * RING + wider;
		}

		if (!this.brain.knows(Trick.SPACING)) {
			return PRESSING + wider;
		}

		// Someone who eats or has no shield for a moment gets no room.
		if (target.isUsingItem() && !this.brain.senses.isShielded()) {
			return PRESSING + wider;
		}

		return (this.brain.swordplay.isAlmostReady() ? AT_REACH : OUT_OF_REACH) + wider;
	}

	/** 1 is to the left, seen from where it looks. */
	private double sideways(LivingEntity target, double distance) {
		float slot = this.brain.part.angle;

		if (!Float.isNaN(slot) && distance > 0.5) {
			double angle = Mth.atan2(this.body.getZ() - target.getZ(), this.body.getX() - target.getX());
			double off = Math.IEEEremainder(slot - angle, Mth.TWO_PI);

			if (Math.abs(off) > 0.3) {
				return Mth.clamp(off / 0.6, -1, 1);
			}
		}

		if (this.brain.caution.turnsTo() != 0) {
			// Around its target, until there is ground behind it again.
			this.strafe = this.brain.caution.turnsTo();
			this.strafeFor = 0;
			return this.strafe;
		}

		boolean hurt = this.body.hurtTime >= JUST_HURT;

		if (hurt && !this.hurt && this.brain.thinksOf()) {
			// Not where the next hit is aimed at.
			this.strafe = this.strafe == 0 ? this.body.getRandom().nextBoolean() ? 1 : -1 : -this.strafe;
			this.strafeFor = 10 + this.body.getRandom().nextInt(8);
		}

		this.hurt = hurt;

		if (--this.strafeFor <= 0) {
			RandomSource random = this.body.getRandom();
			this.strafe = random.nextFloat() < this.brain.skill().strafe() ? random.nextBoolean() ? 1 : -1 : 0;
			this.strafeFor = 7 + random.nextInt(18);
		}

		return this.strafe * 0.8;
	}

	/** Away from others of its group who are too close. */
	private Vec3 apart() {
		Vec3 sum = Vec3.ZERO;

		for (Brain other : this.brain.squad().members()) {
			if (other == this.brain || other.body.level() != this.body.level()) {
				continue;
			}

			Vec3 away = this.body.position().subtract(other.body.position()).horizontal();
			double distance = away.length();

			if (distance < TOO_CLOSE && distance > 0.01) {
				sum = sum.add(away.scale((TOO_CLOSE - distance) / distance));
			}
		}

		return sum;
	}

	/** @param direction of length 1, less to go slower, or zero to stand still */
	void press(Vec3 direction, boolean jumps, boolean dives, boolean runs) {
		float yaw = this.body.getYRot() * Mth.DEG_TO_RAD;
		double sin = Mth.sin(yaw);
		double cos = Mth.cos(yaw);
		double forward = direction.z * cos - direction.x * sin;
		double left = direction.x * cos + direction.z * sin;
		boolean sprints = runs && forward > 0.7 && !this.body.isUsingItem() && this.brain.now() >= this.walksUntil;
		this.brain.bot.steer((float) forward, (float) left, false, sprints);

		if (dives) {
			this.body.setJumping(false);
			// What holding sneak does in water.
			this.body.setDeltaMovement(this.body.getDeltaMovement().add(0, -0.04, 0));
		} else {
			this.body.setJumping(jumps || this.body.isInWater() || this.body.isInLava());
		}
	}

	// Looking

	static float yawOf(Vec3 way) {
		return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
	}

	/** Turns to its target, as well as it can aim. */
	void watch(LivingEntity target) {
		Vec3 eyes = this.body.getEyePosition();
		Vec3 place = this.brain.senses.place();
		double low = place.y + target.getBbHeight() * 0.25;
		double high = place.y + target.getBbHeight() * 0.9;
		Vec3 way = new Vec3(place.x - eyes.x, Mth.clamp(eyes.y, low, high) - eyes.y, place.z - eyes.z);

		if (--this.errorFor <= 0) {
			float error = this.brain.skill().aimError();
			RandomSource random = this.body.getRandom();
			this.errorYaw = (float) random.triangle(0, error);
			this.errorPitch = (float) random.triangle(0, error * 0.6F);
			this.errorFor = 6 + random.nextInt(12);
		}

		this.turn(yawOf(way) + this.errorYaw, (float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())) + this.errorPitch);
	}

	/** Turns a part of the way, faster when it is far off. */
	void turn(float yaw, float pitch) {
		float most = this.brain.skill().turn();
		float off = Math.abs(Mth.degreesDifference(this.body.getYRot(), yaw));
		float speed = Math.min(most, 3 + off * 0.6F);
		this.body.setYRot(Mth.approachDegrees(this.body.getYRot(), yaw, speed));
		this.body.setXRot(Mth.approachDegrees(this.body.getXRot(), Mth.clamp(pitch, -90, 90), speed));
		this.body.setYHeadRot(this.body.getYRot());
	}

	/** Turns at once, such as for throwing something. */
	void lookAt(float yaw, float pitch) {
		this.body.setYRot(yaw);
		this.body.setXRot(pitch);
		this.body.setYHeadRot(yaw);
	}

	/** Looks around while there is nothing to do. */
	private void glance() {
		if (--this.glanceFor <= 0) {
			RandomSource random = this.body.getRandom();
			this.glanceFor = 30 + random.nextInt(90);
			this.glanceYaw = this.body.getYRot() + random.nextInt(140) - 70;
			this.glancePitch = random.nextInt(24) - 10;
		}

		this.body.setYRot(Mth.approachDegrees(this.body.getYRot(), this.glanceYaw, 6));
		this.body.setXRot(Mth.approachDegrees(this.body.getXRot(), this.glancePitch, 4));
		this.body.setYHeadRot(this.body.getYRot());
	}

	/** Lets go of all keys. */
	void rest() {
		this.stand();
		this.press(Vec3.ZERO, false, false, false);
	}
}
