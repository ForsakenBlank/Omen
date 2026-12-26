package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.features.possess.Possession;

import net.minecraft.world.entity.monster.Creeper;

/** The fuse of a creeper burns as long as always. Another click puts it out. */
final class Fuse implements Power {
	@Override
	public void use(Possession inside) {
		Creeper creeper = (Creeper) inside.mob();

		// Somebody lit it with flint and steel, and that cannot be stopped.
		if (!creeper.isIgnited()) {
			creeper.setSwellDir(creeper.getSwellDir() > 0 ? -1 : 1);
		}
	}

	@Override
	public void stop(Possession inside) {
		Creeper creeper = (Creeper) inside.mob();

		if (!creeper.isRemoved() && !creeper.isIgnited()) {
			creeper.setSwellDir(-1);
		}
	}
}
