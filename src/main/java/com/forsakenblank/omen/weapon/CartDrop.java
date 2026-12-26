package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.log.LifeEntry;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** NUL-13: one TNT minecart that a null member puts down. It is a strike like that of a super weapon, so all of their rules and the ceasefire count for it. */
public final class CartDrop implements Salvo {
	/** When there is no room for one more explosive after this, there is none. In ticks. */
	private static final int PATIENCE = 20;
	/** How long it can wait for its turn to go off. */
	private static final int SPARE = 100;

	/** @param fuse in ticks */
	public record Plan(int fuse, float power, float damage, boolean fire, boolean breaks) {
	}

	private final Plan plan;
	private final float yaw;
	private final Predicate<Entity> spared;
	private boolean made;

	private CartDrop(Plan plan, float yaw, Predicate<Entity> spared) {
		this.plan = plan;
		this.yaw = yaw;
		this.spared = spared;
	}

	/**
	 * Puts one down.
	 *
	 * @param user   the bot
	 * @param person who it counts for in the block log
	 * @param spared who it never hurts
	 * @return false when the rules do not let it
	 */
	public static boolean place(OmenServer omen, ServerPlayer user, LifeEntry.Person person, Vec3 place, Plan plan, Predicate<Entity> spared) {
		Aim aim = new Aim(Aim.Kind.HIT, place, BlockPos.containing(place));

		try {
			omen.weapons.requireTarget(user, aim);
		} catch (RefusedException e) {
			return false;
		}

		Zone zone = Zone.at(user.getEyePosition(), place, new Zone.Size(1, 0, plan.power * 2));
		omen.weapons.start(new Strike(omen, user, person, aim, zone, new Strike.Rules(0, false, plan.breaks, false, false, false), new CartDrop(plan, user.getYRot() + 90, spared)));
		return true;
	}

	@Override
	public boolean fire(Strike strike, int ticks) {
		if (!this.made && strike.hasRoom()) {
			this.made = true;
			Vec3 place = strike.target();
			strike.add(new PlacedCart(strike, place, this.yaw, this.plan.fuse, new Blast(this.plan.power, this.plan.damage, this.plan.fire, false)), this.plan.fuse + SPARE);
			strike.level().playSound(null, place.x, place.y, place.z, SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 1, 1);
		}

		return this.made || ticks > PATIENCE;
	}

	@Override
	public boolean spares(Entity victim) {
		return this.spared.test(victim);
	}
}
