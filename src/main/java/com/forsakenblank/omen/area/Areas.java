package com.forsakenblank.omen.area;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.StopReason;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Every {@link Area} that is somewhere now, of all abilities. They are kept by kind and by chunk, so asking what is at a place
 * is quick, and costs nothing while there are none of that kind. They are never saved.
 */
public final class Areas {
	private static final int CHECK_EVERY = 20;

	private final OmenServer omen;
	/** Only has kinds of which there is at least one. */
	private final Map<Class<?>, Kind<?>> kinds = new HashMap<>();

	/** All areas of one kind, the oldest first. */
	private static final class Kind<A extends Area> {
		private final List<A> all = new ArrayList<>();
		private final Map<Level, Long2ObjectMap<List<A>>> chunks = new IdentityHashMap<>();

		private List<A> near(Level level, int x, int z) {
			Long2ObjectMap<List<A>> inLevel = this.chunks.get(level);
			List<A> found = inLevel == null ? null : inLevel.get(ChunkPos.asLong(x, z));
			return found == null ? List.of() : found;
		}

		private void index(A area) {
			Long2ObjectMap<List<A>> inLevel = this.chunks.computeIfAbsent(area.level(), level -> new Long2ObjectOpenHashMap<>());
			forChunks(area.box(), (x, z) -> inLevel.computeIfAbsent(ChunkPos.asLong(x, z), chunk -> new ArrayList<>(1)).add(area));
		}

		private void forget(A area) {
			Long2ObjectMap<List<A>> inLevel = this.chunks.get(area.level());

			if (inLevel == null) {
				return;
			}

			forChunks(area.box(), (x, z) -> {
				long chunk = ChunkPos.asLong(x, z);
				List<A> here = inLevel.get(chunk);

				if (here != null && here.remove(area) && here.isEmpty()) {
					inLevel.remove(chunk);
				}
			});

			if (inLevel.isEmpty()) {
				this.chunks.remove(area.level());
			}
		}
	}

	@FunctionalInterface
	private interface ChunkAction {
		void run(int x, int z);
	}

	public Areas(OmenServer omen) {
		this.omen = omen;
	}

	private static void forChunks(AABB box, ChunkAction action) {
		int toX = SectionPos.blockToSectionCoord(box.maxX);
		int toZ = SectionPos.blockToSectionCoord(box.maxZ);

		for (int x = SectionPos.blockToSectionCoord(box.minX); x <= toX; x++) {
			for (int z = SectionPos.blockToSectionCoord(box.minZ); z <= toZ; z++) {
				action.run(x, z);
			}
		}
	}

	// Asking

	/** The areas on the running server when there is at least one of this kind, and otherwise null. The first thing that every mixin asks. */
	public static @Nullable Areas having(Class<? extends Area> kind, Level level) {
		OmenServer omen = level instanceof ServerLevel ? OmenServer.get() : null;
		return omen != null && omen.areas.has(kind) ? omen.areas : null;
	}

	public boolean has(Class<? extends Area> kind) {
		return this.kinds.containsKey(kind);
	}

	@SuppressWarnings("unchecked")
	private <A extends Area> @Nullable Kind<A> kind(Class<A> kind) {
		return (Kind<A>) this.kinds.get(kind);
	}

	public <A extends Area> List<A> all(Class<A> kind) {
		Kind<A> areas = this.kind(kind);
		return areas == null ? List.of() : List.copyOf(areas.all);
	}

	/** The ones of one player, the oldest first. */
	public <A extends Area> List<A> of(Class<A> kind, UUID owner) {
		return this.all(kind).stream().filter(area -> area.ownerId().equals(owner)).toList();
	}

	/** Every area of this kind that a place is in. */
	public <A extends Area> List<A> at(Class<A> kind, Level level, Vec3 place) {
		Kind<A> areas = this.kind(kind);

		if (areas == null) {
			return List.of();
		}

		List<A> near = areas.near(level, SectionPos.blockToSectionCoord(place.x), SectionPos.blockToSectionCoord(place.z));
		return near.isEmpty() ? List.of() : near.stream().filter(area -> area.contains(place)).toList();
	}

	/** Every area of this kind that could reach into a box. */
	public <A extends Area> List<A> near(Class<A> kind, Level level, AABB box) {
		Kind<A> areas = this.kind(kind);
		// There are never many of one kind, and a box can be large. So this does not go through all of its chunks.
		return areas == null || !areas.chunks.containsKey(level) ? List.of() : areas.all.stream().filter(area -> area.level() == level && area.box().intersects(box)).toList();
	}

	// Changes

	@SuppressWarnings("unchecked")
	public <A extends Area> void add(A area) {
		Kind<A> areas = (Kind<A>) this.kinds.computeIfAbsent(area.getClass(), kind -> new Kind<A>());
		areas.all.add(area);
		areas.index(area);
	}

	/** For an area that goes along with someone. */
	public <A extends Area> void move(A area, ServerLevel level, Vec3 centre) {
		if (area.isOver() || area.level() == level && area.centre().equals(centre)) {
			return;
		}

		@SuppressWarnings("unchecked")
		Kind<A> areas = (Kind<A>) this.kinds.get(area.getClass());
		areas.forget(area);
		area.place(level, centre);
		areas.index(area);
	}

	/** Does nothing when it is gone already. */
	public <A extends Area> void end(A area, Area.End reason) {
		if (area.isOver()) {
			return;
		}

		area.setOver();
		@SuppressWarnings("unchecked")
		Kind<A> areas = (Kind<A>) this.kinds.get(area.getClass());
		areas.all.remove(area);
		areas.forget(area);

		if (areas.all.isEmpty()) {
			this.kinds.remove(area.getClass());
		}

		try {
			area.ended(reason);
		} catch (RuntimeException e) {
			Omen.LOGGER.error("An area of {} had an error at its end", area.activation().feature().id(), e);
		}
	}

	/**
	 * For {@code Ability#takeBack}. What was put somewhere stays when its owner only dies or leaves, and where the owner is does
	 * not matter for it. Everything else that ends abilities ends it too.
	 */
	public boolean takeBack(Class<? extends Area> kind, ServerPlayer owner, StopReason reason) {
		if (reason == StopReason.DEATH || reason == StopReason.LOGOUT || reason == StopReason.ARENA) {
			return false;
		}

		List<? extends Area> own = this.of(kind, owner.getUUID());
		own.forEach(area -> this.end(area, Area.End.TAKEN));
		return !own.isEmpty();
	}

	/** Ends all of them, also those of players who are not here. */
	public void clear() {
		this.everything().forEach(area -> this.end(area, Area.End.TAKEN));
	}

	private List<Area> everything() {
		List<Area> all = new ArrayList<>();
		this.kinds.values().forEach(kind -> all.addAll(kind.all));
		return all;
	}

	public void tick() {
		if (this.kinds.isEmpty()) {
			return;
		}

		long now = this.omen.scheduler.now();

		for (Area area : this.everything()) {
			// What happened to the ones before can have ended it.
			if (area.isOver()) {
				continue;
			}

			if (area.isDue(now)) {
				this.end(area, Area.End.TIME);
			} else if (area.standsAlone() && now % CHECK_EVERY == 0 && !this.mayStay(area)) {
				this.end(area, Area.End.LOST);
			} else {
				this.tick(area, now);
			}
		}
	}

	private boolean mayStay(Area area) {
		return this.omen.features.mayKeep(area.activation()) && !this.omen.arenas.blocksAt(area.owner(), area.level(), area.centre(), area.activation().feature());
	}

	private void tick(Area area, long now) {
		try {
			area.tick(now - area.startedAt());
		} catch (RuntimeException e) {
			Omen.LOGGER.error("An area of {} had an error and was removed", area.activation().feature().id(), e);
			this.end(area, Area.End.BROKEN);
		}
	}
}
