package com.forsakenblank.omen.features.possess;

import com.forsakenblank.omen.mixin.possess.SquidAccessor;
import com.forsakenblank.omen.movement.MovePhysics;

import java.util.Map;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * How a mob moves while a player is inside of it. The player's own game does this right away, so that it feels the same with
 * any ping. The server uses the same numbers to know what is possible.
 *
 * <p>Mobs that walk are moved by Minecraft, with keys in place of their AI. Mobs that fly or swim go where the player looks.
 */
public final class MobDrive {
	/** How much faster a mob is while the player sprints. The same as Minecraft adds for a player. */
	private static final float SPRINT = 1.3F;
	private static final double SPRINT_IN_THE_AIR = 1.6;
	/** Most mobs have a speed between these. The others have a number that only means something together with their AI. */
	private static final double SLOWEST = 0.17;
	private static final double FASTEST = 0.3;
	/** On land, for mobs that belong in the water. */
	private static final double ON_LAND = 0.2;
	/** What is left of the speed after every tick in the air or in water. */
	private static final double DRAG = 0.9;
	private static final double GRAVITY = 0.08;
	private static final double FALL_DRAG = 0.98;
	/** Ticks on the ground between two hops. */
	private static final int SLIME_WAITS = 10;
	private static final int RABBIT_WAITS = 6;
	/** What a mob gets further in a tick than its own speed: water that flows, a hop, and rounding. */
	private static final double SPARE = 0.15;
	/** How close a wall has to be to climb it. */
	private static final double WALL_DISTANCE = 0.1;
	private static final int LEAST_PITCH = 30;

	/** Mobs that fly, and how many blocks they get far in a tick. */
	private static final Map<EntityType<?>, Double> FLYING = Map.of(
		EntityType.ALLAY, 0.25,
		EntityType.BAT, 0.3,
		EntityType.BEE, 0.28,
		EntityType.BLAZE, 0.25,
		EntityType.GHAST, 0.28,
		EntityType.HAPPY_GHAST, 0.2,
		EntityType.PARROT, 0.28,
		EntityType.PHANTOM, 0.45,
		EntityType.VEX, 0.35);
	/** Mobs that are at home in water, and how fast they are in it. */
	private static final Map<EntityType<?>, Double> SWIMMING = Map.ofEntries(
		Map.entry(EntityType.AXOLOTL, 0.2),
		Map.entry(EntityType.COD, 0.16),
		Map.entry(EntityType.DOLPHIN, 0.42),
		Map.entry(EntityType.DROWNED, 0.14),
		Map.entry(EntityType.ELDER_GUARDIAN, 0.2),
		Map.entry(EntityType.FROG, 0.18),
		Map.entry(EntityType.GLOW_SQUID, 0.2),
		Map.entry(EntityType.GUARDIAN, 0.22),
		Map.entry(EntityType.NAUTILUS, 0.3),
		Map.entry(EntityType.PUFFERFISH, 0.12),
		Map.entry(EntityType.SALMON, 0.2),
		Map.entry(EntityType.SQUID, 0.2),
		Map.entry(EntityType.TADPOLE, 0.12),
		Map.entry(EntityType.TROPICAL_FISH, 0.16),
		Map.entry(EntityType.TURTLE, 0.2),
		Map.entry(EntityType.ZOMBIE_NAUTILUS, 0.3));

	private final Mob mob;
	/** The speed in the air or in water. Kept here, because many mobs change their own in every tick. Null while it walks. */
	private @Nullable Vec3 gliding;
	private int hopWait;
	private boolean hopped;

	/**
	 * What the player wants.
	 *
	 * @param ahead 1 for forward and -1 for back
	 * @param left  1 for left and -1 for right
	 * @param yaw   where the player looks, and not where the mob does
	 */
	public record Wish(float ahead, float left, boolean up, boolean fast, boolean climbs, float yaw, float pitch) {
		private boolean isMoving() {
			return this.ahead != 0 || this.left != 0;
		}

		private boolean isFast() {
			return this.fast && this.ahead > 0;
		}

		/** Straight to where the player looks, also up and down. */
		private Vec3 direction() {
			Vec3 way = Vec3.directionFromRotation(this.pitch, this.yaw).scale(this.ahead)
				.add(Vec3.directionFromRotation(0, this.yaw - 90).scale(this.left))
				.add(0, this.up ? 1 : 0, 0);
			return way.lengthSqr() > 1 ? way.normalize() : way;
		}
	}

	public MobDrive(Mob mob) {
		this.mob = mob;
	}

	public Mob mob() {
		return this.mob;
	}

	// What kind of mob it is

	public static boolean flies(Mob mob) {
		return FLYING.containsKey(mob.getType());
	}

	/** If it swims to where the player looks right now. */
	public static boolean swims(Mob mob) {
		return mob.isInWater() && SWIMMING.containsKey(mob.getType());
	}

	/** If blocks do not stop it. */
	public static boolean passesWalls(Mob mob) {
		return mob instanceof Vex;
	}

	private static boolean hops(Mob mob) {
		return mob instanceof Slime || mob instanceof Rabbit;
	}

	public static boolean canClimb(Mob mob) {
		return mob instanceof Spider;
	}

	public static boolean isBesideWall(Mob mob) {
		return MovePhysics.isBesideWall(mob, WALL_DISTANCE);
	}

	/** How far down or up others see its head turned. Mobs cannot look as steeply as players, and that would give it away. */
	public static float headPitch(Mob mob, float pitch) {
		int most = mob instanceof Slime ? 0 : Math.max(LEAST_PITCH, mob.getMaxHeadXRot());
		return Mth.clamp(pitch, -most, most);
	}

	// How fast it is

	/** How much faster or slower than usual something made it, such as an effect. */
	@SuppressWarnings("unchecked")
	private static double change(Mob mob) {
		double usual = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) mob.getType()).getBaseValue(Attributes.MOVEMENT_SPEED);
		return usual <= 0 ? 1 : mob.getAttributeValue(Attributes.MOVEMENT_SPEED) / usual;
	}

	@SuppressWarnings("unchecked")
	private static float walkingSpeed(Mob mob, boolean fast) {
		double speed;

		if (mob instanceof Slime) {
			// Each size has its own.
			speed = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
		} else {
			double usual = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) mob.getType()).getBaseValue(Attributes.MOVEMENT_SPEED);
			boolean clumsy = usual > FASTEST && SWIMMING.containsKey(mob.getType());
			speed = (clumsy ? ON_LAND : Mth.clamp(usual, SLOWEST, FASTEST)) * change(mob);
		}

		return (float) speed * (fast ? SPRINT : 1);
	}

	private static double glidingSpeed(Mob mob, boolean fast) {
		double speed = flies(mob) ? FLYING.get(mob.getType()) * (mob.isInWater() || mob.isInLava() ? 0.5 : 1) : SWIMMING.getOrDefault(mob.getType(), 0.0);
		return speed * change(mob) * (fast ? SPRINT_IN_THE_AIR : 1);
	}

	/** The most blocks that it can get far in one tick by itself, when nothing pushes it. */
	public static double fastest(Mob mob) {
		// With the drag of the ground, this is where the speed of a mob ends up.
		double speed = walkingSpeed(mob, true);
		double walking = 2.25 * speed * speed;
		return Math.max(walking, glidingSpeed(mob, true)) + SPARE;
	}

	// Moving it

	/** Puts what the player wants where the AI of the mob would put it. Minecraft moves it right after this. */
	public void steer(Wish wish) {
		this.mob.setYRot(wish.yaw());
		this.mob.setYHeadRot(wish.yaw());
		this.mob.setXRot(headPitch(this.mob, wish.pitch()));
		boolean glides = this.glides();
		float speed = walkingSpeed(this.mob, wish.isFast());
		// In water, mobs would hardly move with their own speed. Like this they swim like a player.
		boolean wet = this.isWet();
		float strength = wet ? 1 : speed;
		this.mob.setSpeed(speed);
		this.mob.xxa = wish.left() * strength;
		this.mob.yya = 0;
		this.mob.zza = wish.ahead() * strength;
		this.mob.setJumping(wish.up() && !glides);

		if (this.mob instanceof Spider spider) {
			spider.setClimbing(wish.climbs());

			if (wish.climbs()) {
				// That is how something on a ladder goes up.
				spider.setJumping(true);
			}
		}

		if (hops(this.mob) && !wet) {
			this.hop(wish);
		}

		// Nobody walks in there.
		if (this.mob instanceof Armadillo armadillo && armadillo.isScared()) {
			this.mob.xxa = 0;
			this.mob.zza = 0;
			this.mob.setJumping(false);
		}
	}

	/** If it is in water or lava, and does not walk on it like a strider. */
	private boolean isWet() {
		return (this.mob.isInWater() || this.mob.isInLava()) && !this.mob.canStandOnFluid(this.mob.level().getFluidState(this.mob.blockPosition()));
	}

	/** Slimes and rabbits only get forward by jumping. */
	private void hop(Wish wish) {
		boolean onGround = this.mob.onGround();
		boolean jumps = onGround && this.hopWait <= 0 && (wish.isMoving() || wish.up());

		if (onGround && this.hopWait > 0) {
			this.hopWait--;
		}

		this.mob.setJumping(jumps);

		if (jumps) {
			this.hopped = true;
			this.hopWait = this.mob instanceof Slime ? SLIME_WAITS : wish.isFast() ? 1 : RABBIT_WAITS;

			if (this.mob instanceof Rabbit rabbit) {
				// How high and far it jumps depends on where it thinks that it goes.
				rabbit.getMoveControl().setWantedPosition(rabbit.getX(), rabbit.getY() + (wish.up() ? 1 : 0), rabbit.getZ(), wish.ahead() > 0 ? wish.isFast() ? 1.5 : 1 : 0);
				rabbit.startJumping();
			}
		} else if (onGround) {
			this.mob.xxa = 0;
			this.mob.zza = 0;
		}
	}

	private boolean glides() {
		return flies(this.mob) || swims(this.mob);
	}

	/** Moves a mob that flies or swims. Gives false for one that Minecraft has to move. */
	public boolean glide(Wish wish) {
		if (!this.glides()) {
			this.gliding = null;

			if (this.mob instanceof Squid) {
				// In Minecraft only the server lets them fall.
				Vec3 speed = this.mob.getDeltaMovement();
				this.mob.setDeltaMovement(0, (speed.y - GRAVITY) * FALL_DRAG, 0);
			}

			return false;
		}

		Vec3 before = this.gliding == null ? this.mob.getDeltaMovement() : this.gliding;
		Vec3 speed = before.scale(DRAG).add(wish.direction().scale(glidingSpeed(this.mob, wish.isFast()) * (1 - DRAG)));
		this.mob.setDeltaMovement(speed);
		this.mob.move(MoverType.SELF, speed);
		// Without what a wall took.
		this.gliding = this.mob.getDeltaMovement();

		if (this.mob instanceof Squid) {
			((SquidAccessor) this.mob).omen$setMovementVector(this.gliding);
		}

		return true;
	}

	/** Something pushed it, such as a hit. */
	public void push(Vec3 speed) {
		this.mob.addDeltaMovement(speed);

		if (this.gliding != null) {
			this.gliding = this.gliding.add(speed);
		}
	}

	/** Somebody put it somewhere else. */
	public void stop() {
		this.gliding = null;
		this.mob.setDeltaMovement(Vec3.ZERO);
	}

	/** The player is out, and nothing of what they wanted may go on. */
	public void release() {
		this.stop();
		this.mob.setJumping(false);
		this.mob.setSpeed(0);
		this.mob.xxa = 0;
		this.mob.zza = 0;

		if (this.mob instanceof Spider spider) {
			spider.setClimbing(false);
		}
	}

	/** If it started to hop since the last time this was asked. Others have to see and hear that. */
	public boolean takeHop() {
		boolean result = this.hopped;
		this.hopped = false;
		return result;
	}
}
