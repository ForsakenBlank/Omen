package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.features.possess.Possession;

import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.phys.Vec3;

/** The fireball of a ghast. It opens its mouth for a moment. */
final class Fireball implements Power {
	private static final int GHAST_SHOOTS = 1016;
	private static final int OPEN_TICKS = 10;
	/** It starts this far in front of the ghast, because the ghast is so large. */
	private static final double AHEAD = 4;

	private int open;

	@Override
	public void use(Possession inside) {
		Ghast ghast = (Ghast) inside.mob();
		Vec3 look = inside.look();
		Vec3 from = new Vec3(ghast.getX() + look.x * AHEAD, ghast.getY(0.5) + 0.5, ghast.getZ() + look.z * AHEAD);
		Vec3 way = inside.aim(Shots.RANGE).subtract(from);
		// What is right in front of it would be behind the fireball.
		Vec3 direction = way.dot(look) < AHEAD ? look : way.normalize();
		LargeFireball fireball = new LargeFireball(inside.level(), ghast, direction, ghast.getExplosionPower());
		fireball.setPos(from);
		inside.level().levelEvent(null, GHAST_SHOOTS, ghast.blockPosition(), 0);
		inside.level().addFreshEntity(fireball);
		ghast.setCharging(true);
		this.open = OPEN_TICKS;
	}

	@Override
	public void tick(Possession inside) {
		if (this.open > 0 && --this.open == 0) {
			((Ghast) inside.mob()).setCharging(false);
		}
	}

	@Override
	public void stop(Possession inside) {
		((Ghast) inside.mob()).setCharging(false);
	}
}
