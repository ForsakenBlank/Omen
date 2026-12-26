package com.forsakenblank.omen.weapon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * A minecart with TNT that belongs to a strike. For every player's game it is a normal one with a burning fuse. Everything that
 * makes a normal one explode by itself is off, because that would ask no rules.
 */
abstract class StrikeMinecart extends MinecartTNT implements Explosive {
	/** What tells the games of players that the fuse burns. */
	private static final byte BURNS = 10;

	final Strike strike;
	private final Blast blast;
	private boolean told;

	StrikeMinecart(Strike strike, Blast blast) {
		super(EntityType.TNT_MINECART, strike.level());
		this.strike = strike;
		this.blast = blast;
	}

	/** Shows everyone that it burns, once. They have to know it already, so not before its first tick. */
	final void burn() {
		if (!this.told) {
			this.told = true;
			this.level().broadcastEntityEvent(this, BURNS);
		}
	}

	/** Goes off, or waits for the next tick when there is no time left in this one. */
	final void goOff() {
		if (this.strike.mayExplode()) {
			this.discard();
			this.strike.explode(this, new Vec3(this.getX(), this.getY(0.5), this.getZ()), this.blast, null);
		}
	}

	@Override
	public boolean spares(Entity victim) {
		return !this.strike.mayHurt(victim);
	}

	// What a normal one does

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean riding) {
		return false;
	}

	/** Others of the same strike must not throw it around. */
	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	/** Nobody can break it, and get a cart for it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canCollideWith(Entity other) {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float times, DamageSource source) {
		return false;
	}

	@Override
	protected void explode(@Nullable DamageSource source, double speed) {
	}
}
