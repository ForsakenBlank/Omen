package com.forsakenblank.omen.portal;

import com.forsakenblank.omen.bot.brain.Ground;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/**
 * The one way to make nether portals, for super weapons and for null members. They are scattered in an area, never overlap, and
 * are only pictures: no block is changed for them, so there is nothing to put back, and a crash leaves nothing behind.
 *
 * <p>Look for a place with {@link #find}, and put a portal there with {@link #open}. Whoever opened it closes it again.
 */
public final class Portals {
	/** How many places are looked at until it gives up. */
	private static final int TRIES = 60;
	/** The first ones of those are for portals in full size. */
	private static final int LARGE_TRIES = 30;
	/** How much closer than the furthest place the last tries look. In a cave everything further away is behind a wall. */
	private static final double CLOSER = 0.7;
	/** How many of the ones that can hang in the air do. */
	private static final float HANGING = 0.6F;
	/** The lower edge of one that hangs is at least this far above what it faces. */
	private static final double LOWEST = 1;
	private static final double STEEPEST = 50;
	/** Its sides can stick a bit into the blocks next to it. */
	private static final double SLIM = 0.9;
	/** Above what they face, because that itself can be on the ground. */
	private static final double EYES = 0.6;

	private final List<Portal> all = new ArrayList<>();

	// Where

	/**
	 * Looks for a place for one more portal at random, where it does not touch any other one, does not stick in blocks, and can
	 * be seen from what it faces. Never loads a chunk for it.
	 *
	 * @return null when there is no room
	 */
	public @Nullable PortalSpot find(ServerLevel level, PortalField field, RandomSource random) {
		for (int tries = 0; tries < TRIES; tries++) {
			double late = Math.max(0, tries - LARGE_TRIES + 1) / (double) (TRIES - LARGE_TRIES);
			PortalSpot spot = this.guess(level, field, 1 - CLOSER * tries / TRIES, Mth.lerp(late, 1, field.smallest()), random);

			if (spot != null && this.isFree(level, spot) && Ground.isVisible(level, field.focus().add(0, EYES, 0), spot.centre())) {
				return spot;
			}
		}

		return null;
	}

	/** @param reach how much of the area is used, where 1 is all of it */
	private static @Nullable PortalSpot guess(ServerLevel level, PortalField field, double reach, double scale, RandomSource random) {
		Vec3 focus = field.focus();
		double nearest = field.nearest() * reach;
		double furthest = Math.max(nearest, field.furthest() * reach);
		double angle = random.nextDouble() * Mth.TWO_PI;
		// As likely at the edge as further in.
		double distance = Math.sqrt(Mth.lerp(random.nextDouble(), nearest * nearest, furthest * furthest));
		double x = focus.x + Math.cos(angle) * distance;
		double z = focus.z + Math.sin(angle) * distance;
		double half = PortalSpot.HEIGHT / 2.0 * scale;

		if (!level.isLoaded(BlockPos.containing(x, focus.y, z)) || !level.getWorldBorder().isWithinBounds(x, z)) {
			return null;
		}

		boolean hangs = field.highest() > LOWEST && random.nextFloat() < HANGING;
		double ground = hangs ? focus.y + Mth.lerp(random.nextDouble(), LOWEST, field.highest()) : ground(level, x, focus.y, z, field.uneven());

		if (Double.isNaN(ground)) {
			return null;
		}

		Vec3 centre = new Vec3(x, ground + half, z);
		float yaw = (float) Math.toDegrees(Mth.atan2(centre.x - focus.x, focus.z - centre.z)) + (random.nextFloat() * 2 - 1) * field.turned();
		double down = Math.toDegrees(Mth.atan2(centre.y - focus.y, distance));
		// Not all of them look exactly at it, because that would look too tidy.
		return new PortalSpot(centre, yaw, hangs ? (float) Mth.clamp(down * (0.6 + random.nextDouble() * 0.4), 0, STEEPEST) : 0, scale);
	}

	/** The height of the ground at a place, looked for from above. Not a number when there is none, or when it is water or something that burns. */
	private static double ground(ServerLevel level, double x, double y, double z, int uneven) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + uneven, z).mutable();
		boolean free = false;

		for (int i = 0; i <= 2 * uneven; i++) {
			BlockState state = level.getBlockState(pos);
			VoxelShape shape = state.getCollisionShape(level, pos);

			if (!state.getFluidState().isEmpty()) {
				return Double.NaN;
			}

			if (free && !shape.isEmpty()) {
				return pos.getY() + shape.max(Direction.Axis.Y);
			}

			free = shape.isEmpty();
			pos.move(Direction.DOWN);
		}

		return Double.NaN;
	}

	private boolean isFree(ServerLevel level, PortalSpot spot) {
		for (Portal portal : this.all) {
			if (portal.level() == level && portal.spot().overlaps(spot)) {
				return false;
			}
		}

		for (int x = 0; x < PortalSpot.WIDTH; x++) {
			for (int y = 0; y < PortalSpot.HEIGHT; y++) {
				BlockPos pos = BlockPos.containing(spot.at((x - (PortalSpot.WIDTH - 1) / 2.0) * SLIM, (y - (PortalSpot.HEIGHT - 1) / 2.0) * SLIM, 0));

				if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
					return false;
				}
			}
		}

		return true;
	}

	// Opening and closing

	/**
	 * Opens a portal. It takes a moment until {@link Portal#isOpen}.
	 *
	 * @param longest after how many ticks it breaks by itself, for when whoever opened it forgets it
	 */
	public Portal open(ServerLevel level, PortalSpot spot, int longest) {
		Portal portal = new Portal(level, spot, longest);
		this.all.add(portal);
		return portal;
	}

	/** It breaks apart. Does nothing when it is gone already. */
	public void close(Portal portal) {
		portal.shatter();
		this.all.remove(portal);
	}

	public void tick() {
		if (this.all.isEmpty()) {
			return;
		}

		this.all.forEach(Portal::tick);
		this.all.removeIf(Portal::isGone);
	}

	/** Takes all of them away at once, whoever opened them. */
	public void clear() {
		this.all.forEach(Portal::shatter);
		this.all.clear();
	}
}
