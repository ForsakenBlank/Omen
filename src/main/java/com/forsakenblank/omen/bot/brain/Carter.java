package com.forsakenblank.omen.bot.brain;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** {@link Trick#CARTS}: puts a burning TNT minecart at the feet of its target, and steps back until it went off. In between it fights like everyone else. */
final class Carter extends Craft {
	private static final double REACH = 5.2;
	private static final double FURTHEST = 5.8;
	private static final double SAME_HEIGHT = 3.5;
	private static final double STEPS_BACK = 6;
	/** How much of the way that someone could run until it goes off it thinks of. */
	private static final double AHEAD = 0.6;
	private static final int AFTERWARDS = 6;
	private static final int REFUSED = 40;
	private static final int NO_ROOM = 10;

	private long nextAt;
	private long backUntil;

	Carter(Brain brain) {
		super(brain);
		// Not all of them at once.
		this.nextAt = brain.now() + this.body.getRandom().nextInt(REFUSED);
	}

	@Override
	boolean tick() {
		LivingEntity target = this.brain.focus.target();

		if (target == null || this.brain.belt.isHealing() || !this.brain.senses.sees()) {
			return false;
		}

		if (this.brain.now() < this.backUntil) {
			this.brain.belt.hold(Belt.SWORD);
			this.brain.footwork.watch(target);
			this.brain.footwork.hover(target, STEPS_BACK, 1);
			return true;
		}

		if (this.brain.now() < this.nextAt || !this.body.onGround() || !this.brain.belt.has(Items.TNT_MINECART)
			|| !this.body.closerThan(target, REACH) || Math.abs(target.getY() - this.body.getY()) > SAME_HEIGHT) {
			return false;
		}

		return this.place();
	}

	private boolean place() {
		Vec3 me = this.body.position();
		Vec3 there = this.brain.senses.place();
		Vec3 left = there.add(this.brain.senses.speed().multiply(1, 0, 1).scale(this.brain.habits().cartFuse() * AHEAD * this.brain.skill().foresight())).subtract(me);
		double away = left.horizontalDistance();

		if (away > FURTHEST) {
			left = new Vec3(left.x * FURTHEST / away, left.y, left.z * FURTHEST / away);
		}

		Vec3 found = Ground.find(this.body.level(), me.x + left.x, there.y, me.z + left.z, 1, 4);

		if (found == null || !Ground.isVisible(this.body.level(), this.body.getEyePosition(), found.add(0, 0.5, 0))) {
			this.nextAt = this.brain.now() + NO_ROOM;
			return false;
		}

		Vec3 way = found.subtract(this.body.getEyePosition());
		this.brain.belt.lower();
		this.brain.footwork.lookAt(Footwork.yawOf(way), (float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())));

		if (!this.brain.cause.placeCart(found)) {
			this.nextAt = this.brain.now() + REFUSED;
			return false;
		}

		this.brain.belt.spend(Items.TNT_MINECART, Belt.TOOL);
		this.nextAt = this.brain.now() + this.brain.habits().cartPause() + this.brain.skill().pause();
		this.backUntil = this.brain.now() + this.brain.habits().cartFuse() + AFTERWARDS;
		return true;
	}

	@Override
	void rest() {
		this.backUntil = 0;
	}
}
