package com.forsakenblank.omen.features.blink;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/**
 * Finds where a blink ends. It follows the line the player looks along up to the first wall that is too thick, and then
 * comes back along that line until the whole body fits around it. So nobody ends up in a block, or behind a wall that the
 * line did not go through.
 */
final class BlinkPath {
	/** How far it comes back at a time while looking for room. */
	private static final double BACK = 0.1;
	/** How exactly the end of a wall is found. */
	private static final double STEP = 0.05;
	private static final double TINY = 0.001;
	private static final double TOUCHING = 1.0E-6;

	private final Player player;
	private final Level level;
	private final Vec3 from;
	private final Vec3 look;
	/** The parts of the line that are inside of walls, as distances from the eyes. */
	private final List<Wall> walls = new ArrayList<>();

	private record Wall(double start, double end) {
	}

	private BlinkPath(Player player) {
		this.player = player;
		this.level = player.level();
		this.from = player.getEyePosition();
		this.look = player.getLookAngle();
	}

	/**
	 * Where the feet of the player end up, or null when there is no room at all.
	 *
	 * @param thickness how thick a wall may be to go through it, or 0 for none
	 */
	static @Nullable Vec3 find(Player player, double distance, double thickness) {
		return new BlinkPath(player).find(distance, thickness);
	}

	private @Nullable Vec3 find(double distance, double thickness) {
		double end = this.follow(distance, thickness);

		for (double at = end - TINY; at > 0; at -= BACK) {
			double now = at;

			if (this.walls.stream().noneMatch(wall -> now > wall.start && now < wall.end)) {
				Vec3 feet = this.fit(this.point(at));

				if (feet != null) {
					return feet;
				}
			}
		}

		return null;
	}

	private Vec3 point(double at) {
		return this.from.add(this.look.scale(at));
	}

	/** How far the line gets. Remembers the walls it goes through. */
	private double follow(double distance, double thickness) {
		double at = 0;

		while (at < distance) {
			BlockHitResult hit = this.clip(at, distance);

			if (hit.getType() == HitResult.Type.MISS) {
				return distance;
			}

			double start = Math.max(at, hit.getLocation().distanceTo(this.from));
			double end = thickness > 0 ? this.wallEnd(start, distance) : distance;

			if (end >= distance || this.thickness(hit.getDirection(), start, end) > thickness + STEP) {
				return start;
			}

			this.walls.add(new Wall(start, end));
			at = end;
		}

		return distance;
	}

	private BlockHitResult clip(double start, double end) {
		return this.level.clip(new ClipContext(this.point(start), this.point(end), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.player));
	}

	/** The first place after the start of a wall that is not in a block. */
	private double wallEnd(double start, double distance) {
		double at = start + STEP;

		while (at < distance && this.isInBlock(this.point(at))) {
			at += STEP;
		}

		return at;
	}

	private boolean isInBlock(Vec3 point) {
		BlockPos pos = BlockPos.containing(point);
		VoxelShape shape = this.level.getBlockState(pos).getCollisionShape(this.level, pos, CollisionContext.of(this.player));
		return !shape.isEmpty() && shape.toAabbs().stream().anyMatch(box -> box.move(pos).contains(point));
	}

	/** Looking at a wall from the side makes the way through it longer, but not the wall thicker. */
	private double thickness(Direction front, double start, double end) {
		BlockHitResult back = this.clip(end, start);
		boolean straight = back.getType() != HitResult.Type.MISS && back.getDirection().getAxis() == front.getAxis();
		double part = straight
			? Math.abs(this.look.get(front.getAxis()))
			: Math.max(Math.abs(this.look.x), Math.max(Math.abs(this.look.y), Math.abs(this.look.z)));
		return (end - start) * part;
	}

	/** Places the body around a point on the line, with the eyes there if possible. Gives the feet, or null without room. */
	private @Nullable Vec3 fit(Vec3 point) {
		double width = this.player.getBbWidth();
		double height = this.player.getBbHeight();
		AABB box = AABB.ofSize(point, TINY, TINY, TINY);
		box = this.widen(box, Direction.Axis.X, width, width / 2);
		box = box == null ? null : this.widen(box, Direction.Axis.Z, width, width / 2);
		box = box == null ? null : this.widen(box, Direction.Axis.Y, height, Math.min(height, this.player.getEyeHeight()));

		if (box == null || !this.level.noCollision(this.player, box.deflate(TOUCHING)) || !this.level.getWorldBorder().isWithinBounds(box)) {
			return null;
		}

		return new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
	}

	/**
	 * Makes a box as large as the body in one direction, and moves it away from what is in the way.
	 *
	 * @param before how much of the size should be on the lower side, when there is room
	 */
	private @Nullable AABB widen(AABB box, Direction.Axis axis, double size, double before) {
		double below = -this.room(box, axis, -size);
		double above = this.room(box, axis, size);

		if (below + above + TINY < size) {
			return null;
		}

		double middle = (box.min(axis) + box.max(axis)) / 2;
		double lowest = box.min(axis) - below;
		double start = Mth.clamp(middle - before, lowest, Math.max(lowest, box.max(axis) + above - size));
		Vec3 min = new Vec3(box.minX, box.minY, box.minZ).with(axis, start);
		Vec3 max = new Vec3(box.maxX, box.maxY, box.maxZ).with(axis, start + size);
		return new AABB(min, max);
	}

	private double room(AABB box, Direction.Axis axis, double distance) {
		return Entity.collideBoundingBox(this.player, Vec3.ZERO.with(axis, distance), box, this.level, List.of()).get(axis);
	}
}
