package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.features.possess.Possession;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An evoker calls a row of fangs, one after the other, in the direction that the player looks. */
final class Fangs {
	private static final int COUNT = 16;
	private static final double STEP = 1.25;
	/** How far up and down the ground may be. */
	private static final int HEIGHT = 3;

	private Fangs() {
	}

	static void call(Possession inside) {
		Mob evoker = inside.mob();
		ServerLevel level = inside.level();
		Vec3 look = inside.look();
		float angle = (float) Math.atan2(look.z, look.x);
		evoker.playSound(SoundEvents.EVOKER_CAST_SPELL, 1, 1);

		for (int i = 0; i < COUNT; i++) {
			double x = evoker.getX() + Math.cos(angle) * STEP * (i + 1);
			double z = evoker.getZ() + Math.sin(angle) * STEP * (i + 1);
			double y = ground(level, BlockPos.containing(x, evoker.getY() + HEIGHT, z));

			if (!Double.isNaN(y)) {
				level.addFreshEntity(new EvokerFangs(level, x, y, z, angle, i, evoker));
				level.gameEvent(GameEvent.ENTITY_PLACE, new Vec3(x, y, z), GameEvent.Context.of(evoker));
			}
		}
	}

	/** The top of the first block that they can come out of, from here down. Not a number when there is none. */
	private static double ground(ServerLevel level, BlockPos top) {
		for (int down = 0; down <= HEIGHT * 2; down++) {
			BlockPos pos = top.below(down);
			VoxelShape inTheWay = level.getBlockState(pos).getCollisionShape(level, pos);

			if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) {
				return pos.getY() + (inTheWay.isEmpty() ? 0 : inTheWay.max(Direction.Axis.Y));
			}
		}

		return Double.NaN;
	}
}
