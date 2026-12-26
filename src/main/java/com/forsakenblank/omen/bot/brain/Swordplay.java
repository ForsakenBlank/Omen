package com.forsakenblank.omen.bot.brain;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Decides when and how a bot hits. The hit itself is the one of a player, so that enchantments, shields, armour and all rules count. */
final class Swordplay {
	/** A jump takes about this many ticks until it goes down again. */
	private static final int JUMP = 6;
	private static final double JUMPS_FROM = 3.6;
	/** From here it can jump while it runs up to someone, when it gets there until it comes down again. */
	private static final double RUNS_UP_FROM = 5.2;
	private static final int COMES_DOWN = 8;
	private static final double FAST = 0.1;
	/** Minecraft counts down from 10 when someone was hurt. */
	private static final int JUST_HURT = 9;
	private static final float JUMPS_AGAINST_IT = 0.5F;
	private static final int LANDED = 14;
	/** How often someone who knows it pushes instead of going for a critical hit. */
	private static final float PUSHES = 0.3F;
	private static final double OPENS_FROM = 6;
	private static final int OPENER = 50;
	private static final int REFUSED = 20;
	/** After losing its shield, someone is open for a moment. */
	private static final int AXE_AGAIN = 5;
	private static final float THREAT = 0.75F;
	private static final double IN_DANGER = 4;

	private enum Blow {
		PLAIN,
		/** Jumps, and hits on the way down. */
		CRITICAL,
		/** Sprints right into it. */
		PUSH
	}

	private final Brain brain;
	private final ServerPlayer body;
	private Blow blow = Blow.PLAIN;
	private long nextAt;
	private long jumpedAt = -LANDED;
	private boolean jumps;
	/** If the shield of the target was up the last time it looked. */
	private boolean shieldSeen;
	private boolean wantsAxe;
	/** Until when it wants to start with the axe. */
	private long opensUntil;
	/** If it raises its shield until its next hit. Otherwise it steps back. */
	private boolean guards;
	/** Who it fought the last time it looked. */
	private @Nullable LivingEntity engaged;
	/** If it waits while someone cannot be hurt because of another hit. */
	private boolean patient;
	private boolean hurt;

	Swordplay(Brain brain) {
		this.brain = brain;
		this.body = brain.body;
	}

	/** If {@link Footwork} should jump now. */
	boolean jumps() {
		return this.jumps;
	}

	boolean wantsToPush() {
		return this.blow == Blow.PUSH && this.isAlmostReady();
	}

	/** If it has to be close enough within the next moment. For a critical hit it jumps before that. */
	boolean isAlmostReady() {
		return this.ticksUntilReady() <= (this.blow == Blow.CRITICAL ? JUMP + 2 : 3);
	}

	private double ticksUntilReady() {
		double charging = (1 - this.body.getAttackStrengthScale(0.5F)) * this.body.getCurrentItemAttackStrengthDelay();
		return Math.max(charging, this.nextAt - this.brain.now());
	}

	/** Comes before it moves. */
	void prepare() {
		this.jumps = false;
		LivingEntity target = this.brain.focus.target();

		if (target != this.engaged) {
			this.engaged = target;
			this.patient = this.brain.thinksOf();

			if (target != null && this.brain.thinksOf()) {
				// Runs up to someone new and jumps right into the first hit.
				this.blow = Blow.CRITICAL;
			}
		}

		if (target == null || this.brain.belt.isEating() || this.brain.belt.retreats()) {
			this.shieldSeen = false;
			this.wantsAxe = false;
			this.brain.belt.hold(Belt.SWORD);
			return;
		}

		this.pickWeapon(target);
		this.guard(target);

		if (this.brain.caution.pushes() && this.brain.now() - this.jumpedAt >= LANDED) {
			this.blow = Blow.PUSH;
		}

		if (this.blow == Blow.CRITICAL && this.body.onGround() && !this.body.isInWater() && !this.body.isUsingItem() && this.ticksUntilReady() <= JUMP
			&& this.brain.part.ring == 0 && this.brain.footwork.isInDuel() && this.isThereInTime(target) && this.brain.now() - this.jumpedAt >= LANDED && this.hasRoomAbove()) {
			this.jumps = true;
			this.jumpedAt = this.brain.now();
		}

		this.takeHit();
	}

	/** If its target is in reach by the time that it comes down from a jump. */
	private boolean isThereInTime(LivingEntity target) {
		double reach = this.brain.senses.reachTo(target);

		if (reach < JUMPS_FROM || this.brain.skill().wits() <= 0) {
			return reach < JUMPS_FROM;
		}

		Vec3 way = this.brain.senses.place().subtract(this.body.position()).horizontal().normalize();
		double closing = this.body.getDeltaMovement().subtract(this.brain.senses.speed()).dot(way);
		return reach < RUNS_UP_FROM && closing > FAST && reach - closing * COMES_DOWN < this.body.entityInteractionRange() - this.brain.skill().reachMargin();
	}

	/** Whoever jumps at the moment of a hit is not pushed back as far. */
	private void takeHit() {
		boolean hurt = this.body.hurtTime >= JUST_HURT;

		if (hurt && !this.hurt && this.body.onGround() && !this.body.isInWater() && !this.body.isUsingItem()
			&& this.body.getRandom().nextFloat() < this.brain.skill().wits() * JUMPS_AGAINST_IT && this.hasRoomAbove()) {
			this.jumps = true;
		}

		this.hurt = hurt;
	}

	private boolean hasRoomAbove() {
		return this.body.level().noBlockCollision(this.body, this.body.getBoundingBox().move(0, 0.9, 0));
	}

	private void pickWeapon(LivingEntity target) {
		boolean shield = this.brain.senses.isShielded();

		if (shield && !this.shieldSeen) {
			// Thinks about it once every time that the shield goes up.
			this.wantsAxe = this.body.getRandom().nextFloat() < this.brain.skill().axe();
		} else if (!shield) {
			this.wantsAxe = false;
		}

		this.shieldSeen = shield;

		if (this.brain.knows(Trick.WEAPON_SWAP) && !this.body.closerThan(target, OPENS_FROM)) {
			this.opensUntil = this.brain.now() + OPENER;
		}

		boolean axe = this.brain.belt.hasAxe() && (this.wantsAxe || this.brain.now() < this.opensUntil);
		this.brain.belt.hold(axe ? Belt.AXE : Belt.SWORD);
	}

	/** Raises its shield when a hit is about to come and its own is not. */
	private void guard(LivingEntity target) {
		if (!this.guards || this.ticksUntilReady() < 5 || !this.body.closerThan(target, IN_DANGER) || !Senses.faces(target, this.body.position(), 0.6)) {
			return;
		}

		// An axe would only break it, and then stepping back is better.
		boolean breaks = target.getSecondsToDisableBlocking() > 0;
		boolean ready = !(target instanceof ServerPlayer player) || player.getAttackStrengthScale(0.5F) > THREAT;

		if (ready && !breaks && !target.isUsingItem()) {
			this.brain.belt.block(7);
		}
	}

	/** Comes after it moved and turned. */
	void strike() {
		LivingEntity target = this.brain.focus.target();

		if (target == null || this.brain.now() < this.nextAt || this.brain.belt.isEating() || this.brain.belt.retreats() || !this.brain.senses.sees()) {
			return;
		}

		double reach = this.body.entityInteractionRange() - this.brain.skill().reachMargin();

		if (this.brain.senses.reachTo(target) > reach) {
			return;
		}

		float charge = this.body.getAttackStrengthScale(0.5F);
		boolean shield = this.brain.senses.isShielded();
		boolean breaks = shield && this.brain.belt.holdsAxe();

		if (breaks) {
			// An axe breaks a shield with any hit, but not everyone knows that.
			if (charge < 0.9F && !this.brain.knows(Trick.WEAPON_SWAP)) {
				return;
			}
		} else if (charge < 1 || this.brain.belt.justChanged() || shield && this.brain.knows(Trick.TIMING)) {
			return;
		}

		boolean inJump = this.brain.now() - this.jumpedAt < LANDED && !this.body.onGround();

		// Still on the way up, so it is not critical yet.
		if (inJump && !breaks && this.body.fallDistance <= 0) {
			return;
		}

		// Right after a hit, another one does nothing.
		if (!breaks && (this.patient || this.brain.knows(Trick.TIMING)) && target.invulnerableTime > 10) {
			return;
		}

		if (this.brain.belt.isBlocking()) {
			this.brain.belt.lower();
			return;
		}

		this.hit(target, reach, breaks);
	}

	private void hit(LivingEntity target, double reach, boolean breaks) {
		RandomSource random = this.body.getRandom();
		boolean aimed = this.aimsAt(target, reach);

		// Waits a moment until it looks the right way. The worse it aims, the more often it does not.
		if (!aimed && random.nextFloat() > this.brain.skill().aimError() / 30) {
			return;
		}

		boolean critical = !this.body.onGround() && this.body.fallDistance > 0;
		boolean pushes = !critical && (this.body.isSprinting() || this.blow == Blow.PUSH && (this.brain.knows(Trick.SPRINT_RESET) || this.brain.caution.pushes()));

		if (this.body.isSprinting() != pushes) {
			this.body.setSprinting(pushes);
		}

		if (aimed) {
			if (AttackEntityCallback.EVENT.invoker().interact(this.body, this.body.level(), InteractionHand.MAIN_HAND, target, null) != InteractionResult.PASS) {
				this.nextAt = this.brain.now() + REFUSED;
				return;
			}

			this.body.attack(target);
		}

		double charging = this.body.getCurrentItemAttackStrengthDelay();
		this.body.swing(InteractionHand.MAIN_HAND);
		this.brain.footwork.afterHit(pushes);
		int pause = this.brain.skill().pause() + random.nextInt(this.brain.skill().pauseSpread() + 1);

		if (breaks || this.brain.belt.holdsAxe()) {
			// Goes on with the sword.
			this.wantsAxe = false;
			this.opensUntil = 0;
			this.nextAt = this.brain.now() + AXE_AGAIN + (this.brain.knows(Trick.WEAPON_SWAP) ? 0 : pause);
		} else {
			this.nextAt = this.brain.now() + (long) Math.ceil(charging) + pause;
		}

		this.patient = this.brain.thinksOf();
		this.blow = this.brain.knows(Trick.SPRINT_RESET) && random.nextFloat() < PUSHES ? Blow.PUSH
			: random.nextFloat() < this.brain.skill().critical() ? Blow.CRITICAL
			: Blow.PLAIN;

		boolean blocks = random.nextFloat() < this.brain.skill().block();
		this.guards = blocks && this.brain.knows(Trick.TIMING);

		if (blocks && !this.guards) {
			// Others only hope that it helps.
			this.brain.belt.block(8 + random.nextInt(12));
		}
	}

	/** If what it looks at right now is the target. */
	private boolean aimsAt(LivingEntity target, double reach) {
		Vec3 eyes = this.body.getEyePosition();
		AABB box = target.getBoundingBox().inflate(0.1);
		return box.contains(eyes) || box.clip(eyes, eyes.add(this.body.getLookAngle().scale(reach + 0.5))).isPresent();
	}
}
