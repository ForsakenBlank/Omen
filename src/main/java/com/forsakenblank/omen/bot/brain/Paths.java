package com.forsakenblank.omen.bot.brain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Finds the way for all bots together, a few in each tick. Bots that are close together and want to get to the same place get
 * the same way, because looking for one is by far the most work that a bot makes.
 */
final class Paths {
	/** How long this can take in one tick, in nanoseconds. One is always found. */
	private static final long LONGEST = 1_500_000;
	/** How many blocks Minecraft looks at for one path. */
	private static final int MOST_BLOCKS = 700;
	/** Further away, it only looks for a way to somewhere in between. */
	private static final double FURTHEST = 56;
	private static final float LONGEST_WAY = 110;
	/** How far around the straight way it looks. */
	private static final int MARGIN = 16;
	/** How long a way can be shared, in ticks. */
	private static final int FRESH = 30;
	/** How much the goal can have moved until then. */
	private static final double SAME_GOAL = 2;
	/** How far away from a way someone can be to use it too. */
	private static final double SAME_START = 3;

	private final PathFinder finder = new PathFinder(new PlayerSteps(), MOST_BLOCKS);
	private final Map<ServerLevel, PathBody> bodies = new HashMap<>();
	private final Map<Brain, Wish> wishes = new LinkedHashMap<>();
	private final List<Found> found = new ArrayList<>();
	private long now;

	/** @param about the one it is going to, or null. Only ways to the same one are shared */
	private record Wish(Vec3 goal, @Nullable UUID about) {
	}

	private record Found(Route route, @Nullable UUID about, ServerLevel level, long at) {
	}

	/** The answer comes to {@link Navigator#found}, in this tick or a later one. */
	void ask(Brain brain, Vec3 goal, @Nullable UUID about) {
		// Keeps its place in the line.
		this.wishes.put(brain, new Wish(goal, about));
	}

	void forget(Brain brain) {
		this.wishes.remove(brain);
	}

	void tick() {
		this.now++;

		if (this.wishes.isEmpty()) {
			return;
		}

		this.found.removeIf(old -> this.now - old.at > FRESH);
		long start = System.nanoTime();
		Iterator<Map.Entry<Brain, Wish>> line = this.wishes.entrySet().iterator();

		do {
			Map.Entry<Brain, Wish> next = line.next();
			line.remove();
			Brain brain = next.getKey();

			if (brain.body.isAlive()) {
				Route shared = this.share(brain.body, next.getValue());
				brain.navigator.found(shared == null ? this.find(brain, next.getValue()) : shared);
			}
		} while (line.hasNext() && System.nanoTime() - start < LONGEST);
	}

	/** A way that someone close by got not long ago, or null. */
	private @Nullable Route share(ServerPlayer body, Wish wish) {
		if (wish.about == null) {
			return null;
		}

		for (Found old : this.found) {
			if (!wish.about.equals(old.about) || old.level != body.level() || !old.route.goal().closerThan(wish.goal, SAME_GOAL)) {
				continue;
			}

			// The closest step, and not only the first one, because it can also join in the middle.
			int closest = -1;
			double distance = SAME_START * SAME_START;

			for (int step = 0; step < old.route.size(); step++) {
				double away = old.route.place(step).distanceToSqr(body.position());

				if (away < distance) {
					distance = away;
					closest = step;
				}
			}

			if (closest >= 0 && !old.route.isVertical(closest) && Ground.isClear(body.level(), body.position(), old.route.place(closest))) {
				return old.route.from(closest);
			}
		}

		return null;
	}

	private @Nullable Route find(Brain brain, Wish wish) {
		ServerPlayer body = brain.body;
		ServerLevel level = body.level();
		Vec3 from = body.position();
		Vec3 goal = wish.goal;
		Vec3 way = goal.subtract(from);

		if (way.lengthSqr() > FURTHEST * FURTHEST) {
			goal = from.add(way.normalize().scale(FURTHEST));
		}

		// Someone who jumps right now comes down again.
		BlockPos start = body.blockPosition();
		BlockPos end = BlockPos.containing(goal.x, goal.y - Ground.depth(level, goal.add(0, 0.1, 0), 4) + 0.2, goal.z);
		PathNavigationRegion region = new PathNavigationRegion(level, BlockPos.min(start, end).offset(-MARGIN, -MARGIN, -MARGIN), BlockPos.max(start, end).offset(MARGIN, MARGIN, MARGIN));
		PathBody helper = this.bodies.computeIfAbsent(level, PathBody::new);
		helper.stand(body, brain.deepestJump());
		Path path = this.finder.findPath(region, helper, Set.of(end), LONGEST_WAY, 1, 1);

		if (path == null || path.getNodeCount() == 0) {
			return null;
		}

		List<BlockPos> steps = new ArrayList<>(path.getNodeCount());

		for (int i = 0; i < path.getNodeCount(); i++) {
			steps.add(path.getNodePos(i));
		}

		Route route = new Route(List.copyOf(steps), wish.goal, path.canReach() && goal == wish.goal);
		this.found.add(new Found(route, wish.about, level, this.now));
		return route;
	}

	/** The world closes. */
	void clear() {
		this.wishes.clear();
		this.found.clear();
		this.bodies.clear();
	}
}
