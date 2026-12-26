package com.forsakenblank.omen.bot.brain;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** {@link Trick#SHOOT}: draws its bow while it keeps its distance, and shoots where its target will be. Never through someone of its own side. */
final class Archery extends Craft {
	private static final double FURTHEST = 52;
	/** Closer than this it takes its sword, and further away than the other one its bow again. */
	private static final double TOO_CLOSE = 4.5;
	private static final double FAR_ENOUGH = 7;
	/** With a bow in use, players are slow. */
	private static final double DRAWING_PACE = 0.4;

	/** How arrows fly in Minecraft. */
	private static final double BOW_SPEED = 3;
	private static final double CROSSBOW_SPEED = 3.15;
	private static final double GRAVITY = 0.05;
	private static final double DRAG = 0.99;
	private static final int LONGEST_FLIGHT = 100;
	private static final int FULLY_DRAWN = 20;
	/** How many degrees off it is by how badly it aims. */
	private static final float ERROR = 0.35F;
	/** It lets go when it looks this close to where it wants to, in degrees. */
	private static final float AIMED = 2.5F;
	private static final double IN_THE_WAY = 0.9;

	private boolean shoots;
	private long nextAt;
	private int hesitates;
	private float errorYaw;
	private float errorPitch;

	Archery(Brain brain) {
		super(brain);
		this.misaim();
	}

	/** If it fights with its bow right now. */
	boolean shoots() {
		return this.shoots;
	}

	@Override
	void think() {
		LivingEntity target = this.brain.focus.target();
		boolean can = target != null && this.brain.senses.sees() && !this.brain.belt.isHealing() && this.body.closerThan(target, FURTHEST)
			&& !this.body.closerThan(target, this.shoots ? TOO_CLOSE : FAR_ENOUGH) && (this.brain.belt.canShoot() || CrossbowItem.isCharged(this.brain.belt.special()));

		if (this.shoots && !can) {
			this.stop();
		}

		this.shoots = can;
	}

	private void stop() {
		this.shoots = false;

		if (this.isDrawing()) {
			this.body.stopUsingItem();
		}
	}

	@Override
	void rest() {
		this.stop();
	}

	private boolean isDrawing() {
		return this.body.isUsingItem() && this.body.getUsedItemHand() == InteractionHand.MAIN_HAND && this.body.getUseItem() == this.brain.belt.special();
	}

	@Override
	boolean tick() {
		LivingEntity target = this.brain.focus.target();

		if (!this.shoots || target == null || this.brain.belt.isHealing()) {
			this.stop();
			return false;
		}

		this.brain.navigator.stop();
		this.brain.belt.hold(Belt.SPECIAL);
		ItemStack weapon = this.brain.belt.special();
		boolean crossbow = weapon.getItem() instanceof CrossbowItem;
		Aim aim = this.aim(target, crossbow ? CROSSBOW_SPEED : BOW_SPEED);
		boolean aimed = false;

		if (aim == null) {
			// Too far away or too high up. It gets closer first.
			this.brain.footwork.watch(target);
		} else {
			float yaw = aim.yaw + this.errorYaw;
			float pitch = aim.pitch + this.errorPitch;
			this.brain.footwork.turn(yaw, pitch);
			aimed = Math.abs(Mth.degreesDifference(this.body.getYRot(), yaw)) < AIMED && Math.abs(this.body.getXRot() - pitch) < AIMED;
		}

		this.brain.footwork.hover(target, aim == null ? FAR_ENOUGH : this.brain.habits().bowDistance(), this.isDrawing() ? DRAWING_PACE : 1);

		if (this.brain.belt.justChanged()) {
			return true;
		}

		if (this.isDrawing()) {
			int drawn = this.body.getTicksUsingItem();

			if (crossbow) {
				if (CrossbowItem.isCharged(weapon)) {
					this.body.releaseUsingItem();
				}
			} else if (drawn >= FULLY_DRAWN + this.hesitates && aimed && this.isFree(target)) {
				this.body.releaseUsingItem();
				this.shot();
			}
		} else if (this.brain.now() >= this.nextAt) {
			if (!crossbow || !CrossbowItem.isCharged(weapon)) {
				this.body.gameMode.useItem(this.body, this.body.level(), weapon, InteractionHand.MAIN_HAND);

				if (!this.body.isUsingItem()) {
					this.nextAt = this.brain.now() + FULLY_DRAWN;
				}
			} else if (aimed && this.isFree(target)) {
				this.body.gameMode.useItem(this.body, this.body.level(), weapon, InteractionHand.MAIN_HAND);
				this.shot();
			}
		}

		return true;
	}

	/** Nobody can pick up what it shot, because bots leave nothing behind. */
	private void shot() {
		this.body.level().getEntitiesOfClass(AbstractArrow.class, this.body.getBoundingBox().inflate(6), arrow -> arrow.tickCount == 0 && arrow.getOwner() == this.body)
			.forEach(arrow -> arrow.pickup = AbstractArrow.Pickup.DISALLOWED);
		this.misaim();
		this.nextAt = this.brain.now() + 2 + this.hesitates;
	}

	/** Every shot is off by something else. */
	private void misaim() {
		RandomSource random = this.body.getRandom();
		float error = this.brain.skill().aimError() * ERROR;
		this.errorYaw = (float) random.triangle(0, error);
		this.errorPitch = (float) random.triangle(0, error * 0.6F);
		this.hesitates = this.brain.skill().pause() + random.nextInt(this.brain.skill().pauseSpread() + 1);
	}

	/** If nobody of its own side is between them. They could not be hurt, but the arrow would be lost. */
	private boolean isFree(LivingEntity target) {
		Vec3 from = this.body.getEyePosition();
		Vec3 way = target.getBoundingBox().getCenter().subtract(from);

		for (Brain other : this.brain.squad().members()) {
			if (other != this.brain && other.body.level() == this.body.level() && isInTheWay(other.body, from, way)) {
				return false;
			}
		}

		LivingEntity leader = this.brain.cause.leader();
		return leader == null || leader == target || leader.level() != this.body.level() || !isInTheWay(leader, from, way);
	}

	private static boolean isInTheWay(LivingEntity other, Vec3 from, Vec3 way) {
		Vec3 to = other.getBoundingBox().getCenter().subtract(from);
		double part = to.dot(way) / way.lengthSqr();
		return part > 0 && part < 1 && way.scale(part).distanceToSqr(to) < IN_THE_WAY * IN_THE_WAY;
	}

	private record Aim(float yaw, float pitch) {
	}

	/** Where to look to hit someone who keeps on moving like now. Null when an arrow does not get there. */
	private @Nullable Aim aim(LivingEntity target, double speed) {
		Vec3 from = this.body.getEyePosition().subtract(0, 0.1, 0);
		Vec3 place = this.brain.senses.place().add(0, target.getBbHeight() * 0.6, 0);
		double flight = place.distanceTo(from) / speed;
		Vec3 way = place.add(this.brain.senses.speed().multiply(1, 0, 1).scale(flight * this.brain.skill().foresight())).subtract(from);
		double away = way.horizontalDistance();
		double angle = Mth.atan2(way.y, away);

		// Every try gets closer to it.
		for (int tries = 0; tries < 6; tries++) {
			double height = height(angle, away, speed);

			if (Double.isNaN(height)) {
				return null;
			}

			angle += Mth.atan2(way.y - height, away);
		}

		return Math.abs(angle) > 1.4 ? null : new Aim(Footwork.yawOf(way), (float) -Math.toDegrees(angle));
	}

	/** How high an arrow is after this many blocks, or not a number when it never gets there. */
	private static double height(double angle, double away, double speed) {
		double ahead = Math.cos(angle) * speed;
		double up = Math.sin(angle) * speed;
		double x = 0;
		double y = 0;

		for (int tick = 0; tick < LONGEST_FLIGHT; tick++) {
			if (x + ahead >= away) {
				return y + up * (away - x) / Math.max(ahead, 1.0E-6);
			}

			x += ahead;
			y += up;
			ahead *= DRAG;
			up = up * DRAG - GRAVITY;
		}

		return Double.NaN;
	}
}
