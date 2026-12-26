package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.possess.Possession;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/** A sheep eats the grass that it stands on, which gives it new wool. Takes as long as when it does that by itself. */
final class Graze implements Power {
	/** Tells games that it puts its head down. */
	private static final byte EATS = 10;
	private static final int TICKS = 40;
	/** The grass is gone shortly before the end. */
	private static final int SWALLOWS = 4;
	private static final int BLOCK_BREAKS = 2001;

	private int left;

	@Override
	public void use(Possession inside) throws RefusedException {
		if (!isPlant(inside) && !isOnGrass(inside)) {
			throw new RefusedException(Text.tr("possess.no_grass", "There is no grass here."));
		}

		inside.level().broadcastEntityEvent(inside.mob(), EATS);
		this.left = TICKS;
	}

	private static boolean isPlant(Possession inside) {
		return inside.level().getBlockState(inside.mob().blockPosition()).is(BlockTags.EDIBLE_FOR_SHEEP);
	}

	private static boolean isOnGrass(Possession inside) {
		return inside.level().getBlockState(inside.mob().blockPosition().below()).is(Blocks.GRASS_BLOCK);
	}

	@Override
	public void tick(Possession inside) {
		if (this.left <= 0 || --this.left != SWALLOWS) {
			return;
		}

		Mob sheep = inside.mob();
		ServerLevel level = inside.level();
		BlockPos pos = sheep.blockPosition();
		boolean changesBlocks = level.getGameRules().get(GameRules.MOB_GRIEFING);

		// It can have walked away since then.
		if (isPlant(inside)) {
			if (changesBlocks) {
				level.destroyBlock(pos, false);
			}

			sheep.ate();
		} else if (isOnGrass(inside)) {
			if (changesBlocks) {
				level.levelEvent(BLOCK_BREAKS, pos.below(), Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
				level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
			}

			sheep.ate();
		}
	}
}
