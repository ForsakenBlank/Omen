package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.Possession;
import com.forsakenblank.omen.mixin.possess.ShulkerInvoker;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.projectile.ShulkerBullet;

/** A shulker opens, and shoots a bullet that follows who the player looks at. */
final class ShulkerShot implements Power {
	private static final int OPEN_TICKS = 40;
	private static final int OPEN = 100;

	private int open;

	@Override
	public void use(Possession inside) throws RefusedException {
		Shulker shulker = (Shulker) inside.mob();
		LivingEntity target = inside.target();

		if (target == null) {
			throw new RefusedException(Text.tr("possess.no_target", "Look at someone who is close enough."));
		}

		((ShulkerInvoker) shulker).omen$setRawPeekAmount(OPEN);
		this.open = OPEN_TICKS;
		inside.level().addFreshEntity(new ShulkerBullet(inside.level(), shulker, target, shulker.getAttachFace().getAxis()));
		shulker.playSound(SoundEvents.SHULKER_SHOOT, 2, 1);
	}

	@Override
	public void tick(Possession inside) {
		if (this.open > 0 && --this.open == 0) {
			this.stop(inside);
		}
	}

	@Override
	public void stop(Possession inside) {
		if (!inside.mob().isRemoved()) {
			((ShulkerInvoker) inside.mob()).omen$setRawPeekAmount(0);
		}
	}
}
