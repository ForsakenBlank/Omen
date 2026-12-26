package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.Possession;
import com.forsakenblank.omen.mixin.possess.SquidAccessor;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.fish.Pufferfish;

/** What small animals can do. Minecraft has all of it already. */
final class SmallPowers {
	private SmallPowers() {
	}

	static void egg(Possession inside) throws RefusedException {
		Chicken chicken = (Chicken) inside.mob();

		if (chicken.isBaby()) {
			throw new RefusedException(Text.tr("possess.too_young", "This one is too young for that."));
		}

		// It lays one when this is over, and then the time starts again.
		chicken.eggTime = 1;
	}

	static void puff(Possession inside) {
		Pufferfish fish = (Pufferfish) inside.mob();
		boolean small = fish.getPuffState() == Pufferfish.STATE_SMALL;
		fish.setPuffState(small ? Pufferfish.STATE_FULL : Pufferfish.STATE_SMALL);
		fish.playSound(small ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT, 1, 1);
	}

	static void ink(Possession inside) {
		((SquidAccessor) inside.mob()).omen$spawnInk();
	}

	static void shell(Possession inside) {
		Armadillo armadillo = (Armadillo) inside.mob();

		if (armadillo.isScared()) {
			armadillo.rollOut();
		} else {
			armadillo.rollUp();
		}
	}
}
