package com.forsakenblank.omen.bot;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Walks a body around the simple way: straight ahead, with a jump when something is in the way, and never off a cliff. */
public final class Walker {
	private static final float TURN_SPEED = 25;
	/** How far down it still dares to step. */
	private static final int DEEPEST_STEP = 3;
	private static final double LOOK_AHEAD = 0.8;

	private final LivingEntity body;
	private final Legs legs;
	private @Nullable Vec3 stroll;
	/** Ticks until it does something else while it strolls around. */
	private int strollFor;

	/** How a kind of body is moved. */
	@FunctionalInterface
	public interface Legs {
		void move(float forward, boolean sneaking, boolean sprinting);
	}

	public Walker(LivingEntity body, Legs legs) {
		this.body = body;
		this.legs = legs;
	}

	public void stand(boolean sneaking) {
		this.legs.move(0, sneaking, false);
		this.body.setJumping(this.body.isInWater() || this.body.isInLava());
	}

	/** Turns towards something, a bit more every tick. */
	public void face(Vec3 place) {
		Vec3 way = place.subtract(this.body.getEyePosition());
		float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
		float pitch = (float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance()));
		this.turn(yaw, pitch);
	}

	private void turn(float yaw, float pitch) {
		this.body.setYRot(Mth.approachDegrees(this.body.getYRot(), yaw, TURN_SPEED));
		this.body.setXRot(Mth.approachDegrees(this.body.getXRot(), Mth.clamp(pitch, -90, 90), TURN_SPEED));
		this.body.setYHeadRot(this.body.getYRot());
	}

	/** One tick on the way to a place. Gives false when it is there, or cannot go on. */
	public boolean walkTo(Vec3 goal, double closeEnough, boolean sprinting) {
		Vec3 way = goal.subtract(this.body.position());

		if (way.horizontalDistanceSqr() <= closeEnough * closeEnough) {
			this.stand(false);
			return false;
		}

		float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
		this.turn(yaw, 0);
		boolean facing = Math.abs(Mth.degreesDifference(this.body.getYRot(), yaw)) < 45;

		if (facing && !this.isSafe(way.horizontal().normalize())) {
			this.stand(false);
			return false;
		}

		this.legs.move(facing ? 1 : 0, false, sprinting && facing);
		this.body.setJumping(this.body.isInWater() || this.body.isInLava() || this.body.horizontalCollision && this.body.onGround());
		return true;
	}

	/** Strolls around a place, with a break now and then. Call it every tick. */
	public void stroll(Vec3 home, double radius) {
		RandomSource random = this.body.getRandom();

		if (--this.strollFor <= 0) {
			boolean rest = this.stroll != null || random.nextInt(3) == 0;
			this.stroll = rest ? null : home.add(random.triangle(0, radius), 0, random.triangle(0, radius));
			this.strollFor = rest ? 20 + random.nextInt(50) : 40 + random.nextInt(60);

			if (rest && random.nextBoolean()) {
				this.body.setYRot(this.body.getYRot() + random.nextInt(120) - 60);
				this.body.setYHeadRot(this.body.getYRot());
			}
		}

		if (this.stroll == null) {
			this.stand(false);
		} else if (!this.walkTo(this.stroll, 0.7, false)) {
			this.strollFor = Math.min(this.strollFor, 10);
			this.stroll = null;
		}
	}

	/** If there is something to stand on in this direction, that does not hurt. */
	private boolean isSafe(Vec3 direction) {
		if (!this.body.onGround()) {
			return true;
		}

		Level level = this.body.level();
		BlockPos.MutableBlockPos place = BlockPos.containing(this.body.position().add(direction.scale(LOOK_AHEAD)).add(0, 0.2, 0)).mutable();

		// The blocks that it walks through count too.
		for (int i = 0; i <= DEEPEST_STEP; i++) {
			BlockState state = level.getBlockState(place);

			if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || state.getFluidState().is(FluidTags.LAVA)) {
				return false;
			}

			if (!state.getCollisionShape(level, place).isEmpty() || state.getFluidState().is(FluidTags.WATER)) {
				return true;
			}

			place.move(0, -1, 0);
		}

		return false;
	}
}
