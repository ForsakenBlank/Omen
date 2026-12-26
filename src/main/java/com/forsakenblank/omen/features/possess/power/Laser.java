package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.Possession;
import com.forsakenblank.omen.mixin.possess.GuardianInvoker;

import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;

import org.jspecify.annotations.Nullable;

/** The beam of a guardian. It takes a while until it hurts, and hiding behind something ends it. */
final class Laser implements Power {
	/** Tells games to play its sound. */
	private static final byte STARTS = 21;
	private static final double RANGE = 24;

	private @Nullable LivingEntity target;
	private int ticks;

	@Override
	public void use(Possession inside) throws RefusedException {
		LivingEntity target = inside.target();

		if (target == null) {
			throw new RefusedException(Text.tr("possess.no_target", "Look at someone who is close enough."));
		}

		if (this.target != target) {
			this.target = target;
			this.ticks = 0;
			((GuardianInvoker) inside.mob()).omen$setActiveAttackTarget(target.getId());
			inside.level().broadcastEntityEvent(inside.mob(), STARTS);
		}
	}

	@Override
	public void tick(Possession inside) {
		LivingEntity target = this.target;

		if (target == null) {
			return;
		}

		Guardian guardian = (Guardian) inside.mob();

		if (!inside.canStillHit(target, RANGE)) {
			this.stop(inside);
			return;
		}

		if (++this.ticks < guardian.getAttackDuration()) {
			return;
		}

		float damage = 1 + (inside.level().getDifficulty() == Difficulty.HARD ? 2 : 0) + (guardian instanceof ElderGuardian ? 2 : 0);
		target.hurtServer(inside.level(), guardian.damageSources().indirectMagic(guardian, guardian), damage);
		guardian.doHurtTarget(inside.level(), target);
		this.stop(inside);
	}

	@Override
	public void stop(Possession inside) {
		this.target = null;

		if (!inside.mob().isRemoved()) {
			((GuardianInvoker) inside.mob()).omen$setActiveAttackTarget(0);
		}
	}
}
