package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.area.Forceful;
import com.forsakenblank.omen.features.bubble.BubbleRules;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A blue wither skull of a super weapon. */
final class StrikeSkull extends WitherSkull implements Explosive, Forceful {
	/** What a blue skull keeps of its speed in every tick. */
	private static final double INERTIA = 0.73;
	/** Slightly too slow at first. Its speed then changes, which is what makes Minecraft tell players how strongly it is driven. */
	private static final double FIRST = 0.9;
	/** For how many ticks players are told everything about it. */
	private static final int TELL_TICKS = 3;

	private final Strike strike;
	private final Blast blast;
	private final Hit hit;
	/** It hit something, but there was no time left in that tick. */
	private boolean waiting;

	/**
	 * What a direct hit does.
	 *
	 * @param damage   in half hearts
	 * @param strength of the wither effect, where 1 is Wither I and 0 is none
	 * @param time     of the effect, in ticks
	 */
	record Hit(float damage, int strength, int time) {
	}

	/** @param speed in blocks per tick */
	StrikeSkull(Strike strike, Vec3 place, Vec3 direction, double speed, Blast blast, Hit hit) {
		super(EntityType.WITHER_SKULL, strike.level());
		this.strike = strike;
		this.blast = blast;
		this.hit = hit;
		this.setPos(place);
		this.setOwner(strike.shooter());
		this.setDangerous(true);
		// Keeps exactly this speed.
		this.accelerationPower = speed * (1 - INERTIA) / INERTIA;
		this.shoot(direction.x, direction.y, direction.z, (float) (speed * FIRST), 0);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public void tick() {
		if (this.waiting) {
			this.goOff();
			return;
		}

		if (this.tickCount <= TELL_TICKS) {
			this.needsSync = true;
		}

		super.tick();
	}

	/** The hit or the explosion, whichever does more. */
	@Override
	public double force() {
		return Math.max(this.hit.damage, BubbleRules.damage(this.blast.power(), 0) * this.blast.damage());
	}

	/** Goes through everyone who it must not hurt. */
	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && this.strike.mayHurt(entity);
	}

	@Override
	protected void onHit(HitResult result) {
		if (result instanceof EntityHitResult entity) {
			this.hurt(entity.getEntity());
		}

		this.goOff();
	}

	private void hurt(Entity victim) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		DamageSource source = this.damageSources().witherSkull(this, this.getOwner());
		boolean hurt = this.hit.damage <= 0 || victim.hurtServer(level, source, this.hit.damage);

		if (hurt && this.hit.strength > 0 && this.hit.time > 0 && victim instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(MobEffects.WITHER, this.hit.time, this.hit.strength - 1), this.getEffectSource());
		}
	}

	private void goOff() {
		if (this.strike.mayExplode()) {
			this.discard();
			this.strike.explode(this, this.position(), this.blast, null);
		} else {
			this.waiting = true;
		}
	}
}
