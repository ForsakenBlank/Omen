package com.forsakenblank.omen.features.smokebomb;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.Features;

import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** One cloud. Everyone sees that it is there, and only its particles are sent, never who is inside. */
final class Smoke extends Area {
	private static final int PUFF_EVERY = 4;
	/** The thick smoke of campfires stays for up to 130 ticks, and fades during the last 60. */
	private static final int THICK_UNTIL = 90;
	/** How much of the radius the particles are spread by. They are close together in the middle. */
	private static final double SPREAD = 0.42;

	private final double sight;
	private final boolean seesThrough;
	private boolean started;

	Smoke(Activation activation, ServerLevel level, Vec3 centre, double radius, long time) {
		super(activation, level, centre, radius, time);
		this.sight = activation.setting(Features.SMOKE_BOMB.sight);
		this.seesThrough = activation.setting(Features.SMOKE_BOMB.seesThrough);
	}

	/** How far someone inside can see. */
	double sight() {
		return this.sight;
	}

	/** If it does nothing to the eyes of this player. */
	boolean isClearFor(UUID player) {
		return this.seesThrough && this.isOwn(player);
	}

	@Override
	protected void tick(long age) {
		double size = this.radius() * this.radius();

		if (!this.started) {
			this.started = true;
			this.puff(ParticleTypes.CAMPFIRE_COSY_SMOKE, size * 5);
		} else if (age % PUFF_EVERY == 0) {
			// Near the end only what is gone quickly, so that nobody believes they are still hidden.
			if (this.ticksLeft() > THICK_UNTIL) {
				this.puff(ParticleTypes.CAMPFIRE_COSY_SMOKE, size * 0.8);
			}

			this.puff(ParticleTypes.LARGE_SMOKE, size * 1.5);
		}
	}

	/** One packet with many of them, also for games that show few particles. */
	private void puff(SimpleParticleType particle, double count) {
		Vec3 centre = this.centre();
		double spread = this.radius() * SPREAD;
		this.level().sendParticles(particle, true, true, centre.x, centre.y, centre.z, (int) Math.ceil(count), spread, spread * 0.8, spread, 0.004);
	}
}
