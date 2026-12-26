package com.forsakenblank.omen.weapon;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** TNT that falls from the sky. Its fuse only starts to burn when it landed. For every player's game it is normal TNT. */
final class StrikeTnt extends PrimedTnt implements Explosive {
	/** What players are told while it falls. Their game takes it away by itself when this is over. */
	private static final int LONG_FUSE = 20 * 600;
	/** How long the TNT stays on the games of players after its time, for when it has to wait for its turn. */
	private static final int SPARE = 2;
	private static final double FAR_BELOW = 16;
	private static final double DRAG = 0.98;
	private static final double GRAVITY = 0.04;
	private static final int LONGEST_FALL = 600;

	private final Strike strike;
	private final Blast blast;
	private final @Nullable Dig dig;
	/** How many ticks are left after it landed. */
	private int left;
	private boolean landed;

	StrikeTnt(Strike strike, Vec3 place, Vec3 speed, Blast blast, int fuse, @Nullable Dig dig) {
		super(strike.level(), place.x, place.y, place.z, strike.shooter());
		this.strike = strike;
		this.blast = blast;
		this.left = fuse;
		this.dig = dig;
		this.setDeltaMovement(speed);
		this.setFuse(LONG_FUSE);
	}

	/** The speed to the side with which TNT gets there while it falls this deep. */
	static Vec3 throwTo(Vec3 from, double x, double z, double depth) {
		double way = 0;
		double speed = 0;
		int ticks = 0;

		while (way < depth && ticks < LONGEST_FALL) {
			speed += GRAVITY;
			way += speed;
			speed *= DRAG;
			ticks++;
		}

		// Every tick it gets a bit slower, so it goes this much further than its first step.
		double steps = (1 - Math.pow(DRAG, Math.max(1, ticks))) / (1 - DRAG);
		return new Vec3((x - from.x) / steps, 0, (z - from.z) / steps);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** Others of the same strike must not throw it around. */
	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	private void land() {
		if (!this.landed) {
			this.landed = true;
			this.setFuse(this.left + SPARE);
		}
	}

	@Override
	public boolean spares(Entity victim) {
		return !this.strike.mayHurt(victim);
	}

	/** Goes off on top of the bubble. */
	@Override
	public void caught() {
		this.land();
	}

	/** The same way of falling as in Minecraft, because the games of players work it out too. Portals and currents do nothing. */
	@Override
	public void tick() {
		if (this.landed && --this.left <= 0) {
			if (this.strike.mayExplode()) {
				this.discard();
				this.strike.explode(this, new Vec3(this.getX(), this.getY(0.0625), this.getZ()), this.blast, this.dig);
			}

			return;
		}

		this.applyGravity();
		this.move(MoverType.SELF, this.getDeltaMovement());
		this.setDeltaMovement(this.getDeltaMovement().scale(DRAG));

		if (this.onGround()) {
			this.setDeltaMovement(this.getDeltaMovement().multiply(0.7, -0.5, 0.7));

			this.land();
		}

		if (this.getY() < this.level().getMinY() - FAR_BELOW) {
			this.discard();
		}
	}
}
