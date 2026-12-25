package com.forsakenblank.omen.weapon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Where someone looks, up to a distance. Goes through air, plants and everything else without a body, and never loads a chunk.
 * The server and the player's own game work it out in the same way.
 *
 * @param place just in front of what was hit
 * @param block what was hit
 */
public record Aim(Kind kind, Vec3 place, BlockPos block) {
	/** So that the place is not inside of the block. */
	private static final double IN_FRONT = 0.05;

	public enum Kind {
		HIT,
		/** There is nothing in that direction, or it is too far away. */
		NOTHING,
		/** The world is not loaded that far. */
		NOT_LOADED
	}

	public static Aim find(Player player, double range) {
		Level level = player.level();
		Vec3 from = player.getEyePosition();
		Vec3 to = from.add(player.getLookAngle().scale(range));
		boolean diving = player.isEyeInFluid(FluidTags.WATER) || player.isEyeInFluid(FluidTags.LAVA);
		ClipContext context = new ClipContext(from, to, ClipContext.Block.COLLIDER, diving ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY, player);
		return BlockGetter.traverseBlocks(from, to, new Chunks(level), (chunks, pos) -> {
			if (level.isOutsideBuildHeight(pos)) {
				return null;
			}

			LevelChunk chunk = chunks.at(pos);

			if (chunk == null) {
				return new Aim(Kind.NOT_LOADED, Vec3.atCenterOf(pos), pos.immutable());
			}

			BlockState state = chunk.getBlockState(pos);

			if (state.isAir()) {
				return null;
			}

			BlockHitResult solid = context.getBlockShape(state, level, pos).clip(from, to, pos);
			BlockHitResult fluid = context.getFluidShape(state.getFluidState(), level, pos).clip(from, to, pos);
			BlockHitResult hit = solid == null || fluid != null && from.distanceToSqr(fluid.getLocation()) < from.distanceToSqr(solid.getLocation()) ? fluid : solid;
			return hit == null ? null : new Aim(Kind.HIT, hit.getLocation().add(hit.getDirection().getUnitVec3().scale(IN_FRONT)), hit.getBlockPos().immutable());
		}, chunks -> new Aim(Kind.NOTHING, to, BlockPos.containing(to)));
	}

	/** Remembers the last chunk, because most steps stay in the same one. */
	private static final class Chunks {
		private final Level level;
		private @Nullable LevelChunk last;

		private Chunks(Level level) {
			this.level = level;
		}

		private @Nullable LevelChunk at(BlockPos pos) {
			int x = SectionPos.blockToSectionCoord(pos.getX());
			int z = SectionPos.blockToSectionCoord(pos.getZ());

			if (this.last == null || this.last.getPos().x != x || this.last.getPos().z != z) {
				this.last = this.level.getChunkSource().getChunkNow(x, z);
			}

			return this.last;
		}
	}
}
