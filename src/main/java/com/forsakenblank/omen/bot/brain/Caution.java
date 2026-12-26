package com.forsakenblank.omen.bot.brain;

import java.util.Comparator;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * NUL-16: what a bot looks out for while it fights: explosives and fire around it, someone who aims at it or comes down on it,
 * and drops behind it or behind its target. How often it thinks of each of them is in {@link Skill#wits}, and it decides once
 * for every time that something happens. {@link Footwork}, {@link Swordplay} and {@link Belt} do something about it.
 */
final class Caution {
	/** From this close, explosives are dangerous. */
	private static final double DANGEROUS = 6;
	private static final int RUNS = 9;
	private static final double MOVED = 2;
	/** Closer than this, a bow is no reason to stop hitting. */
	private static final double SHOT_FROM = 6;
	/** How long it stays behind its shield while someone only aims, in ticks. */
	private static final int COVERS_FOR = 40;
	private static final int COVER = 6;
	private static final float ZIGZAG = 0.65F;
	private static final double ZIGZAG_ROOM = 2;
	/** How many ticks before someone lands on it that it steps aside. */
	private static final double LAST_MOMENT = 12;
	private static final double CLOSE = 4.5;
	/** How far behind someone it looks for a drop. */
	private static final double[] BEHIND = {1.5, 2.6};
	private static final int PARTS = 1000;

	private final Brain brain;
	private final ServerPlayer body;
	private @Nullable Vec3 danger;
	private @Nullable Vec3 refuge;

	private boolean aimed;
	private long aimedSince;
	private boolean covers;
	private boolean zigzags;
	private int zig = 1;
	private int zigFor;

	private boolean attackedFromAbove;
	private boolean dodges;
	private @Nullable Vec3 aside;

	private boolean atEdge;
	/** The side to walk around its target, 1 for left and -1 for right, or 0 when it is not at an edge. */
	private int turnsTo;
	private boolean targetAtEdge;
	private boolean pushes;

	Caution(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	// What the others ask

	/** Where it runs to because of something that is about to explode or that burns, or null. */
	@Nullable Vec3 refuge() {
		return this.refuge;
	}

	/** If it stays behind its shield because someone aims at it. */
	boolean covers() {
		return this.covers;
	}

	/** Which way to get out from under someone who falls down on it, or null. */
	@Nullable Vec3 aside() {
		return this.aside;
	}

	int turnsTo() {
		return this.turnsTo;
	}

	/** If its next hit should push its target down somewhere. */
	boolean pushes() {
		return this.pushes;
	}

	/** Changes the direction again and again while someone aims at it. */
	Vec3 weave(Vec3 way) {
		if (!this.zigzags || way == Vec3.ZERO || !this.body.onGround()) {
			return way;
		}

		if (--this.zigFor <= 0) {
			this.zig = -this.zig;
			this.zigFor = 6 + this.body.getRandom().nextInt(8);
		}

		Vec3 turned = way.yRot(this.zig * ZIGZAG);
		return Ground.isSafe(this.body, turned, this.brain.deepestStep()) && Ground.isClear(this.body.level(), this.body.position(), this.body.position().add(turned.scale(ZIGZAG_ROOM))) ? turned : way;
	}

	// Thinking

	void think() {
		if (this.brain.skill().wits() <= 0) {
			this.rest();
			return;
		}

		this.lookForDanger();
		this.lookForEdges();
	}

	private void lookForDanger() {
		Vec3 from = this.findDanger();

		if (from == null) {
			this.danger = null;
			this.refuge = null;
		} else if (this.refuge == null || this.danger == null || !from.closerThan(this.danger, MOVED) || this.body.position().closerThan(this.refuge, 1.2)) {
			this.danger = from;
			this.refuge = from.equals(this.body.position()) ? BrainService.findPlace(this.body.level(), from, 2, 6) : this.brain.footwork.findRefuge(from, RUNS, false);
		}
	}

	/** Where the closest thing is that it should get away from. Its own place when that is on fire. */
	private @Nullable Vec3 findDanger() {
		if (Ground.isHot(this.body)) {
			return this.body.position();
		}

		return this.body.level().getEntities(this.body, this.body.getBoundingBox().inflate(DANGEROUS), this::isDangerous).stream()
			.min(Comparator.comparingDouble(this.body::distanceToSqr)).map(Entity::position).orElse(null);
	}

	private boolean isDangerous(Entity other) {
		// The carts of strikes always burn, but do not say so. They are never saved, and normal ones are.
		boolean explodes = other instanceof PrimedTnt || other instanceof MinecartTNT cart && (cart.isPrimed() || !cart.shouldBeSaved()) || other instanceof Creeper creeper && creeper.getSwellDir() > 0;
		return explodes && this.notices(other) && !this.brain.cause.isHarmless(other);
	}

	/** The same answer every time for the same thing, so that it does not notice it a bit later after all. */
	private boolean notices(Entity other) {
		return Math.floorMod(other.getUUID().hashCode() * 31 + this.body.getUUID().hashCode(), PARTS) < this.brain.skill().wits() * PARTS;
	}

	private void lookForEdges() {
		LivingEntity target = this.brain.focus.target();

		if (target == null || !this.body.closerThan(target, CLOSE) || !this.body.onGround()) {
			this.atEdge = false;
			this.turnsTo = 0;
			this.targetAtEdge = false;
			this.pushes = false;
			return;
		}

		Vec3 me = this.body.position();
		Vec3 there = target.position();
		Vec3 back = me.subtract(there).horizontal().normalize();
		boolean behindMe = this.isDrop(me, back);

		if (behindMe && !this.atEdge) {
			this.turnsTo = this.brain.thinksOf() ? this.saferSide(there, back) : 0;
		} else if (!behindMe) {
			this.turnsTo = 0;
		}

		this.atEdge = behindMe;
		boolean behindThem = target.onGround() && this.isDrop(there, back.scale(-1));
		this.pushes = behindThem && (this.targetAtEdge ? this.pushes : this.brain.thinksOf());
		this.targetAtEdge = behindThem;
	}

	private boolean isDrop(Vec3 from, Vec3 way) {
		for (double far : BEHIND) {
			if (Ground.isDrop(this.body.level(), from.add(way.scale(far)), this.brain.deepestStep())) {
				return true;
			}
		}

		return false;
	}

	/** On which side of its target there is ground behind it. */
	private int saferSide(Vec3 there, Vec3 back) {
		int first = this.body.getRandom().nextBoolean() ? 1 : -1;
		double away = this.body.position().subtract(there).horizontalDistance();

		for (int side : new int[] {first, -first}) {
			// Seen from its target, going to the left turns this way.
			Vec3 turned = back.yRot(side * -Mth.HALF_PI);

			if (!this.isDrop(there.add(turned.scale(away)), turned)) {
				return side;
			}
		}

		return first;
	}

	// Every tick

	void tick() {
		if (this.brain.skill().wits() <= 0) {
			return;
		}

		LivingEntity target = this.brain.focus.target();
		this.minds(target != null && this.brain.senses.sees() && !this.body.closerThan(target, SHOT_FROM) && this.brain.senses.isAimedAt());
		this.dodge(target != null && this.brain.senses.isComingDown());
	}

	private void minds(boolean aims) {
		if (aims && !this.aimed) {
			boolean thinks = this.brain.thinksOf();
			this.aimedSince = this.brain.now();
			this.covers = thinks && this.brain.belt.canBlock();
			this.zigzags = thinks && !this.covers;
		} else if (!aims) {
			this.covers = false;
			this.zigzags = false;
		}

		this.aimed = aims;

		if (this.covers) {
			if (this.brain.now() - this.aimedSince > COVERS_FOR || this.brain.belt.isHealing()) {
				this.covers = false;
				this.zigzags = true;
			} else {
				this.brain.belt.block(COVER);
			}
		}
	}

	private void dodge(boolean falls) {
		if (falls && !this.attackedFromAbove) {
			this.dodges = this.brain.thinksOf();
			this.aside = null;
		}

		this.attackedFromAbove = falls;

		if (!falls || !this.dodges) {
			this.aside = null;
			return;
		}

		Vec3 speed = this.brain.senses.speed();
		double time = (this.brain.senses.place().y - this.body.getY()) / -speed.y;

		if (this.aside == null && time < LAST_MOMENT) {
			this.aside = this.findAside(speed.horizontal());
		}
	}

	/** Across the way of whoever comes, because that is the hardest to follow. */
	private @Nullable Vec3 findAside(Vec3 comes) {
		RandomSource random = this.body.getRandom();
		double angle = comes.lengthSqr() < 0.01 ? random.nextDouble() * Mth.TWO_PI : Mth.atan2(comes.z, comes.x) + (random.nextBoolean() ? 1 : -1) * Mth.HALF_PI;

		for (int tries = 0; tries < 4; tries++) {
			Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));

			if (Ground.isSafe(this.body, way, this.brain.deepestStep()) && Ground.isClear(this.body.level(), this.body.position(), this.body.position().add(way.scale(ZIGZAG_ROOM)))) {
				return way;
			}

			angle += tries == 0 ? Math.PI : Mth.HALF_PI;
		}

		return null;
	}

	/** Forgets everything. */
	void rest() {
		this.danger = null;
		this.refuge = null;
		this.aimed = false;
		this.covers = false;
		this.zigzags = false;
		this.attackedFromAbove = false;
		this.aside = null;
		this.atEdge = false;
		this.turnsTo = 0;
		this.targetAtEdge = false;
		this.pushes = false;
	}
}
