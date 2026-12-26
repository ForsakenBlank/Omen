package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import java.util.Comparator;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * {@link Trick#DIVE}: takes off with an elytra, gets above its target with rockets, and dives. Right before it gets there it
 * puts its chestplate back on, because a mace only smashes while its user falls and does not glide. When the mace throws it
 * back up, it dives again. Where there is no room for that, it stays on the ground.
 *
 * <p>The way down is worked out in advance: it tries different ways to look, and takes the one that ends closest to the target.
 */
final class Flight extends Craft {
	private static final double FURTHEST = 48;
	private static final double HEADROOM = 2;
	private static final int LONGEST_LEAP = 20;
	private static final int LONGEST_CLIMB = 120;
	private static final int LONGEST_DIVE = 100;
	private static final int LONGEST_FALL = 80;
	/** After something went wrong it stays on the ground at least this long, in ticks. */
	private static final int GAVE_UP = 60;
	/** How long a rocket pushes at least. */
	private static final int BOOST = 14;
	private static final double FAST_ENOUGH = 0.9;
	private static final float CLIMB_TURN = 35;
	private static final float DIVE_TURN = 45;
	/** Less than this above its target is not worth a dive. */
	private static final double SHALLOW = 5;
	/** Going up faster than this after a hit, it was thrown there. */
	private static final double THROWN = 0.35;
	/** How often it misses on purpose is its aim error divided by this. */
	private static final float NEVER_HITS = 20;
	private static final double SMASHES_FROM = 1.6;

	/** The ways to look that it tries on the way down. */
	private static final float[] PITCHES = {-20, 5, 25, 40, 52, 64, 76, 87};
	private static final float[] TURNS = {0, 25, -25, 70, -70, 180};
	private static final int LOOKS_AHEAD = 60;
	private static final int PLAN_EVERY = 2;
	/** How gliding works in Minecraft. */
	private static final double GRAVITY = 0.08;
	/** While it goes down slower than this, falling does not count. */
	private static final double COUNTS_FROM = -0.5;
	private static final double DEEP_ENOUGH = 6;

	private enum Stage {
		GROUND,
		/** Jumps, and opens its elytra in the air. */
		LEAP,
		CLIMB,
		DIVE,
		/** Falls without the elytra, and hits. */
		FALL,
		/** Was thrown up by its mace. */
		RISE,
		/** Has nobody to fight anymore, and glides down. */
		LAND
	}

	private Stage stage = Stage.GROUND;
	private long since;
	private long nextAt;
	private long boostUntil;
	/** The one that pushed it last, which can still be going. */
	private @Nullable FireworkRocketEntity rocket;
	private boolean strikes;
	/** How far next to its target it dives this time. */
	private Vec3 miss = Vec3.ZERO;
	private float yaw;
	private float pitch;
	private long plannedAt;

	Flight(Brain brain) {
		super(brain);
		// Not all of them at once.
		this.nextAt = brain.now() + this.body.getRandom().nextInt(GAVE_UP);
	}

	@Override
	boolean isBusy() {
		return this.stage != Stage.GROUND;
	}

	private void go(Stage stage) {
		this.stage = stage;
		this.since = this.brain.now();
	}

	private int age() {
		return (int) (this.brain.now() - this.since);
	}

	/** Back to fighting on the ground. */
	private void stop(int pause) {
		this.brain.belt.wearWings(false);
		this.body.stopFallFlying();
		this.brain.belt.hold(Belt.SWORD);
		this.nextAt = this.brain.now() + pause + this.body.getRandom().nextInt(GAVE_UP / 2);
		this.go(Stage.GROUND);
	}

	@Override
	void rest() {
		if (this.isBusy()) {
			this.stop(GAVE_UP);
		}
	}

	// Taking off

	@Override
	void think() {
		LivingEntity target = this.brain.focus.target();

		if (this.stage == Stage.GROUND && target != null && this.brain.now() >= this.nextAt && this.isAble() && this.hasRoom(target)
			&& this.body.getRandom().nextFloat() < this.brain.skill().items()) {
			this.brain.belt.lower();
			this.brain.navigator.stop();
			this.brain.belt.wearWings(true);
			this.go(Stage.LEAP);
		}
	}

	private boolean isAble() {
		return this.body.onGround() && !this.body.isInWater() && !this.body.isPassenger() && !this.brain.belt.isHealing()
			&& this.brain.belt.hasWings() && this.brain.belt.special().is(Items.MACE) && this.brain.belt.has(Items.FIREWORK_ROCKET)
			&& !Mechanics.isOff(RuleSettings.ELYTRA) && !Mechanics.isOff(RuleSettings.MACE_HITS);
	}

	/** If it can get up here, and down there. Under a roof it cannot. */
	private boolean hasRoom(LivingEntity target) {
		if (!this.brain.senses.sees() || !this.body.closerThan(target, FURTHEST)) {
			return false;
		}

		double height = this.brain.habits().diveHeight();
		Vec3 me = this.body.getEyePosition();
		Vec3 over = target.getEyePosition().add(0, height + HEADROOM, 0);
		return Ground.isVisible(this.body.level(), me, me.add(0, height * 0.6 + HEADROOM, 0))
			&& Ground.isVisible(this.body.level(), target.getEyePosition(), over)
			&& Ground.isVisible(this.body.level(), me.add(0, height * 0.6, 0), over);
	}

	// Flying

	@Override
	boolean tick() {
		LivingEntity target = this.brain.focus.target();

		if (this.stage == Stage.GROUND) {
			return false;
		}

		if (this.body.isInWater() || this.body.isInLava()) {
			this.stop(GAVE_UP);
			return false;
		}

		if (target == null && this.stage != Stage.LAND) {
			if (this.body.onGround()) {
				this.stop(0);
				return false;
			}

			this.go(Stage.LAND);
		}

		switch (this.stage) {
			case LEAP -> this.leap(target);
			case CLIMB -> this.climb(target);
			case DIVE -> this.dive(target);
			case FALL -> this.fall(target);
			case RISE -> this.rise(target);
			default -> this.land();
		}

		return true;
	}

	private void leap(LivingEntity target) {
		Vec3 way = target.position().subtract(this.body.position()).horizontal();
		this.look(Footwork.yawOf(way), -50, CLIMB_TURN);
		this.brain.footwork.press(Vec3.ZERO, this.body.onGround(), false, false);

		if (this.age() > LONGEST_LEAP) {
			this.stop(GAVE_UP);
		} else if (!this.body.onGround() && this.body.getDeltaMovement().y < 0.25 && this.body.tryToStartFallFlying()) {
			this.boost();
			this.go(Stage.CLIMB);
		}
	}

	/** Gives false when there are no rockets left. */
	private boolean boost() {
		boolean used = this.brain.belt.use(Items.FIREWORK_ROCKET, Belt.TOOL);
		this.boostUntil = this.brain.now() + BOOST;
		this.rocket = !used ? null : this.body.level().getEntitiesOfClass(FireworkRocketEntity.class, this.body.getBoundingBox().inflate(3), rocket -> rocket.getOwner() == this.body)
			.stream().max(Comparator.comparingInt(Entity::getId)).orElse(null);
		// The mace needs a while until it hits with everything it has.
		this.brain.belt.hold(Belt.SPECIAL);
		return used;
	}

	private void climb(LivingEntity target) {
		int height = this.brain.habits().diveHeight();
		Vec3 me = this.body.position();
		Vec3 left = target.position().add(this.brain.senses.speed().multiply(10, 0, 10)).add(0, height + HEADROOM, 0).subtract(me);
		double above = me.y - target.getY();
		double away = left.horizontalDistance();

		if (!this.body.isFallFlying() || this.age() > LONGEST_CLIMB) {
			// It bumped into something, or never gets there.
			this.startDown(target, above);
			return;
		}

		if (above >= height * 0.85 && away < Math.max(6, above * 0.7) || above >= height * 1.6 && away < above) {
			this.startDive();
			this.dive(target);
			return;
		}

		float pitch = (float) -Math.toDegrees(Mth.atan2(left.y, away));
		Vec3 ahead = this.body.getEyePosition().add(this.body.getLookAngle().scale(5));

		if (!Ground.isVisible(this.body.level(), this.body.getEyePosition(), ahead)) {
			// Over whatever is in the way.
			pitch = -80;
		}

		this.look(Footwork.yawOf(left), Math.max(-80, pitch), CLIMB_TURN);

		if (this.brain.now() >= this.boostUntil && this.body.getDeltaMovement().length() < FAST_ENOUGH && !this.boost()) {
			this.startDown(target, above);
		}
	}

	/** When it cannot get any higher. */
	private void startDown(LivingEntity target, double above) {
		if (above >= SHALLOW && this.body.isFallFlying()) {
			this.startDive();
		} else {
			this.startFall(false);
		}
	}

	private void startDive() {
		RandomSource random = this.body.getRandom();
		boolean hits = random.nextFloat() > this.brain.skill().aimError() / NEVER_HITS;
		double angle = random.nextDouble() * Mth.TWO_PI;
		double off = hits ? 0 : 5 + random.nextDouble() * 2;
		this.miss = new Vec3(Math.cos(angle) * off, 0, Math.sin(angle) * off);
		this.plannedAt = -PLAN_EVERY;
		this.brain.belt.hold(Belt.SPECIAL);
		this.go(Stage.DIVE);
	}

	private void dive(LivingEntity target) {
		if (!this.body.isFallFlying() || this.age() > LONGEST_DIVE) {
			this.startFall(this.age() <= LONGEST_DIVE);
			return;
		}

		Vec3 speed = this.body.getDeltaMovement();
		Vec3 goal = this.brain.senses.place().add(this.miss);
		Vec3 left = goal.subtract(this.body.position());
		double close = 3.2 + speed.length() * 2;

		if (left.lengthSqr() < close * close && -left.y < 4 - speed.y * 3 || -left.y < 1) {
			this.startFall(true);
			this.fall(target);
			return;
		}

		if (this.rocket != null && !this.rocket.isRemoved()) {
			// It still pushes where it looks, and gets there straight away.
			this.yaw = Footwork.yawOf(left);
			this.pitch = (float) -Math.toDegrees(Mth.atan2(left.y + 1, left.horizontalDistance()));
		} else if (this.brain.now() - this.plannedAt >= PLAN_EVERY) {
			this.plannedAt = this.brain.now();
			this.plan(goal, this.brain.senses.speed().scale(this.brain.skill().foresight()));
		}

		this.look(this.yaw, this.pitch, DIVE_TURN);
	}

	/** Finds out where to look so that it comes down as close to the target as possible. */
	private void plan(Vec3 goal, Vec3 moves) {
		Vec3 way = goal.subtract(this.body.position());
		float direct = Footwork.yawOf(way);
		double best = Double.MAX_VALUE;

		for (float pitch : PITCHES) {
			for (float turn : TURNS) {
				double score = this.glide(way, moves, direct + turn, pitch);

				if (score < best) {
					best = score;
					this.yaw = direct + turn;
					this.pitch = pitch;
				}
			}
		}
	}

	/** How bad it is to look like this all the way down: how far next to the target it ends, and a bit for how long it takes and for not falling. */
	private double glide(Vec3 way, Vec3 moves, float yaw, float pitch) {
		double tilt = Math.toRadians(pitch);
		double flat = Math.cos(tilt);
		double lookX = -Math.sin(Math.toRadians(yaw));
		double lookZ = Math.cos(Math.toRadians(yaw));
		double lift = flat * flat;
		Vec3 now = this.body.getDeltaMovement();
		double speedX = now.x;
		double speedY = now.y;
		double speedZ = now.z;
		double x = 0;
		double y = 0;
		double z = 0;
		double fall = this.body.fallDistance;

		for (int tick = 1; tick <= LOOKS_AHEAD; tick++) {
			double along = Math.sqrt(speedX * speedX + speedZ * speedZ);
			speedY += GRAVITY * (lift * 0.75 - 1);

			if (speedY < 0) {
				double pushed = speedY * -0.1 * lift;
				speedX += lookX * pushed;
				speedY += pushed;
				speedZ += lookZ * pushed;
			}

			if (tilt < 0) {
				double pulled = along * -Math.sin(tilt) * 0.04;
				speedX -= lookX * pulled;
				speedY += pulled * 3.2;
				speedZ -= lookZ * pulled;
			}

			speedX = (speedX + (lookX * along - speedX) * 0.1) * 0.99;
			speedY *= 0.98;
			speedZ = (speedZ + (lookZ * along - speedZ) * 0.1) * 0.99;
			x += speedX;
			y += speedY;
			z += speedZ;
			fall = speedY > COUNTS_FROM ? Math.min(fall, 1) : fall - speedY;

			// On the height of its head.
			if (y <= way.y + 1.5) {
				double offX = way.x + moves.x * tick - x;
				double offZ = way.z + moves.z * tick - z;
				return Math.sqrt(offX * offX + offZ * offZ) + tick * 0.03 + Math.max(0, DEEP_ENOUGH - fall) * 0.4;
			}
		}

		// It is still too high up.
		return 100 + y - way.y;
	}

	// Hitting

	/** @param strikes if it hits when it gets there */
	private void startFall(boolean strikes) {
		this.brain.belt.wearWings(false);
		this.body.stopFallFlying();
		this.brain.belt.hold(strikes ? Belt.SPECIAL : Belt.SWORD);
		this.strikes = strikes;
		this.go(Stage.FALL);
	}

	private void fall(LivingEntity target) {
		this.steerInAir(target);

		if (this.strikes && this.body.fallDistance >= SMASHES_FROM && this.brain.senses.reachTo(target) <= this.body.entityInteractionRange() && this.brain.senses.canSee(target)) {
			this.smash(target);
		} else if (this.body.onGround() || this.age() > LONGEST_FALL) {
			this.stop(this.brain.habits().divePause());
		}
	}

	private void steerInAir(LivingEntity target) {
		Vec3 way = target.getEyePosition().subtract(this.body.getEyePosition());
		this.brain.footwork.lookAt(Footwork.yawOf(way), (float) Mth.clamp(-Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())), -90, 90));
		Vec3 ahead = way.horizontal();
		this.brain.footwork.press(ahead.lengthSqr() < 0.3 ? Vec3.ZERO : ahead.normalize(), false, false, false);
	}

	private void smash(LivingEntity target) {
		this.strikes = false;

		if (AttackEntityCallback.EVENT.invoker().interact(this.body, this.body.level(), InteractionHand.MAIN_HAND, target, null) != InteractionResult.PASS) {
			return;
		}

		// Sprinting would only push, and not hit as hard.
		this.body.setSprinting(false);
		this.body.attack(target);
		this.body.swing(InteractionHand.MAIN_HAND);

		if (this.body.getDeltaMovement().y > THROWN) {
			this.brain.belt.wearWings(true);
			this.go(Stage.RISE);
		}
	}

	private void rise(LivingEntity target) {
		this.steerInAir(target);

		if (this.body.onGround() || this.age() > LONGEST_FALL) {
			this.stop(this.brain.habits().divePause());
		} else if (this.body.getDeltaMovement().y < 0.1) {
			double above = this.body.getY() - target.getY();

			if (above >= SHALLOW && Ground.isVisible(this.body.level(), this.body.getEyePosition(), target.getEyePosition()) && this.body.tryToStartFallFlying()) {
				this.startDive();
			} else {
				this.startFall(true);
			}
		}
	}

	private void land() {
		if (this.body.onGround() || !this.body.isFallFlying() || this.age() > LONGEST_CLIMB * 2) {
			this.stop(0);
			return;
		}

		this.look(this.body.getYRot(), 30, CLIMB_TURN);
	}

	private void look(float yaw, float pitch, float most) {
		this.brain.footwork.lookAt(Mth.approachDegrees(this.body.getYRot(), yaw, most), Mth.approachDegrees(this.body.getXRot(), pitch, most));
	}
}
