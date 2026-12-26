package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.Possession;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** An enderman teleports to where the player looks, and there down to the ground. */
final class EnderStep {
	private static final double RANGE = 32;
	/** Away from the wall that the player looks at. */
	private static final double BACK = 0.5;

	private EnderStep() {
	}

	static void use(Possession inside) throws RefusedException {
		Mob mob = inside.mob();
		ServerLevel level = inside.level();
		Vec3 from = mob.position();
		Vec3 to = inside.aim(RANGE).subtract(inside.look().scale(BACK));
		inside.requireMove(to);

		// Gives false when it would be stuck there, or in water.
		if (!mob.randomTeleport(to.x, Math.floor(to.y), to.z, true)) {
			throw new RefusedException(Text.tr("possess.no_room", "There is no room to teleport to over there."));
		}

		level.gameEvent(GameEvent.TELEPORT, from, GameEvent.Context.of(mob));
		level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, mob.getSoundSource(), 1, 1);
		mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
		inside.putHere();
	}
}
