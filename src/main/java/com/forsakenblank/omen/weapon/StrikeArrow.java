package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.area.Forceful;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** An arrow of a super weapon. Nobody can pick it up, and it is gone soon after it landed. */
final class StrikeArrow extends Arrow implements Explosive, Forceful {
	/** How long it sticks in the ground, in ticks. */
	private static final int STAYS = 40;
	private static final int BURNS = 100;
	/** One in this many can be heard. Hundreds of them would only be noise. */
	private static final int HEARD = 4;
	/** Minecraft rounds the damage up, so a tiny bit too much would be half a heart more. */
	private static final double ROUNDING = 0.001;

	private final Strike strike;
	private final double damage;

	/**
	 * @param item   an arrow, or a tipped one
	 * @param damage in half hearts
	 */
	StrikeArrow(Strike strike, Vec3 place, Vec3 speed, ItemStack item, double damage, boolean burns) {
		super(strike.level(), place.x, place.y, place.z, item, null);
		this.strike = strike;
		this.damage = damage;
		this.setOwner(strike.shooter());
		// Every arrow of a player can be picked up, unless this is said after it has its owner.
		this.pickup = AbstractArrow.Pickup.DISALLOWED;
		this.shoot(speed.x, speed.y, speed.z, (float) speed.length(), 0);
		this.setSilent(this.random.nextInt(HEARD) != 0);

		if (burns) {
			this.igniteForTicks(BURNS);
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** On the other side it would be a normal arrow. */
	@Override
	public boolean canUsePortal(boolean riding) {
		return false;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public double force() {
		return this.damage;
	}

	/** Goes through everyone who it must not hurt. */
	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && this.strike.mayHurt(entity);
	}

	/** In Minecraft the damage depends on how fast it is. This one always does the same. */
	@Override
	protected void onHitEntity(EntityHitResult result) {
		this.setBaseDamage(Math.max(0, this.damage - ROUNDING) / Math.max(0.01, this.getDeltaMovement().length()));
		super.onHitEntity(result);
	}

	@Override
	protected void tickDespawn() {
		if (this.inGroundTime >= STAYS) {
			this.discard();
		}
	}
}
