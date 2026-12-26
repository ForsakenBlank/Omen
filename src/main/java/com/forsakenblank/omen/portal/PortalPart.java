package com.forsakenblank.omen.portal;

import com.mojang.math.Transformation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;

import org.joml.Vector3f;

/**
 * One block of a portal. It is only the picture of a block: nothing bumps into it, nobody can go through it to another world,
 * and it is never saved. Games without Omen show it as well.
 */
final class PortalPart extends Display.BlockDisplay {
	/** How many times further away than normal it can be seen. */
	private static final float VIEW_RANGE = 3;
	/** Nothing with a size of exactly 0 can be drawn. */
	private static final float CLOSED = 0.001F;

	private final PortalSpot spot;
	/** The corner of the block, from the middle of the portal. */
	private final Vector3f corner;

	/** @param glows if it is as bright at night and in caves */
	PortalPart(ServerLevel level, PortalSpot spot, BlockState block, double x, double y, double z, boolean glows) {
		super(EntityType.BLOCK_DISPLAY, level);
		this.spot = spot;
		this.corner = new Vector3f((float) x, (float) y, (float) z);
		this.setBlockState(block);
		this.setViewRange(VIEW_RANGE);

		if (glows) {
			this.setBrightnessOverride(Brightness.FULL_BRIGHT);
		}

		// All parts are at the same place and turned in the same way. Only what is drawn is moved, so they always fit together.
		this.snapTo(spot.centre(), spot.yaw(), spot.pitch());
		this.resize(0, 0);
	}

	/**
	 * Grows or shrinks out of the middle of the portal.
	 *
	 * @param size  1 for as large as it should be, and 0 for closed
	 * @param ticks how long that takes
	 */
	void resize(double size, int ticks) {
		float scale = (float) Math.max(CLOSED, size * this.spot.scale());
		this.setTransformationInterpolationDelay(0);
		this.setTransformationInterpolationDuration(ticks);
		this.setTransformation(new Transformation(new Vector3f(this.corner).mul(scale), null, new Vector3f(scale), null));
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** There can be hundreds of them where many explosions happen, and none of them cares. */
	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public boolean canUsePortal(boolean riding) {
		return false;
	}
}
