package com.forsakenblank.omen.features.footprints;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.smokebomb.SmokeService;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.permission.Levels;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Remembers where players walked, for as long as Footprints can show it. Does nothing while nobody online can use Footprints. */
public final class FootprintService {
	private static final int LOOK_EVERY = 5;
	private static final int CLEAN_EVERY = 1200;
	private static final double STEP = 1.5;
	/** Teleporting is not walking. */
	private static final double LONGEST_STEP = 8;
	/** Enough for 5 minutes of running. */
	private static final int MOST = 1200;
	private static final double FEET = 0.14;
	private static final double ABOVE_GROUND = 0.06;

	private final OmenServer omen;
	private final Map<UUID, Track> tracks = new HashMap<>();
	private boolean recording;

	public FootprintService(OmenServer omen) {
		this.omen = omen;
	}

	/**
	 * One footprint.
	 *
	 * @param look   who the player looked like, which decides the colour
	 * @param unseen if nobody could tell that a player walked there
	 */
	record Step(long time, ResourceKey<Level> world, Vec3 place, UUID look, boolean unseen) {
	}

	/** The last steps of one player. The oldest ones are written over. */
	static final class Track {
		private final Step[] steps = new Step[MOST];
		private int next;
		private int count;
		private @Nullable Vec3 last;
		private @Nullable ResourceKey<Level> lastWorld;
		private boolean left;

		private void add(Step step) {
			this.steps[this.next] = step;
			this.next = (this.next + 1) % MOST;
			this.count = Math.min(MOST, this.count + 1);
		}

		int size() {
			return this.count;
		}

		/** @param back 0 for the newest */
		Step get(int back) {
			return this.steps[Math.floorMod(this.next - 1 - back, MOST)];
		}

		/** Stays the same for a step while newer ones are added. */
		int slot(int back) {
			return Math.floorMod(this.next - 1 - back, MOST);
		}
	}

	Map<UUID, Track> tracks() {
		return this.tracks;
	}

	public void tick() {
		long now = this.omen.scheduler.now();

		if (now % LOOK_EVERY != 0) {
			return;
		}

		this.recording = this.omen.server.getPlayerList().getPlayers().stream()
			.anyMatch(player -> this.omen.permissions.levels(player.getUUID(), Features.FOOTPRINTS) != Levels.NONE)
			|| ItemKinds.ABILITY.isUsed(this.omen, Features.FOOTPRINTS);

		if (!this.recording) {
			this.tracks.clear();
			return;
		}

		for (ServerPlayer player : this.omen.server.getPlayerList().getPlayers()) {
			this.look(player, this.omen.identity.plainLook(player), this.omen.identity.isUnseen(player) || SmokeService.isInside(player), now);
		}

		this.omen.bots.bodies().forEach(bot -> this.look(bot, bot.getUUID(), SmokeService.isInside(bot), now));
		this.omen.decoys.mannequins().forEach(decoy -> this.look(decoy, decoy.getUUID(), SmokeService.isInside(decoy), now));

		if (now % CLEAN_EVERY == 0) {
			long oldest = now - Footprints.LONGEST_TICKS;
			this.tracks.values().removeIf(track -> track.count == 0 || track.get(0).time < oldest);
		}
	}

	private void look(LivingEntity walker, UUID look, boolean unseen, long now) {
		if (!walker.onGround() || walker.isPassenger() || walker.isSpectator()) {
			return;
		}

		Track track = this.tracks.computeIfAbsent(walker.getUUID(), id -> new Track());
		Vec3 place = walker.position();
		ResourceKey<Level> world = walker.level().dimension();
		boolean known = track.last != null && world.equals(track.lastWorld);
		double distance = known ? track.last.distanceTo(place) : 0;

		if (known && distance < STEP) {
			return;
		}

		if (known && distance <= LONGEST_STEP) {
			track.left = !track.left;
			// Next to the line they walk on, first one foot and then the other.
			Vec3 way = place.subtract(track.last).horizontal().normalize();
			double side = track.left ? FEET : -FEET;
			track.add(new Step(now, world, new Vec3(place.x + way.z * side, place.y + ABOVE_GROUND, place.z - way.x * side), look, unseen));
		}

		track.last = place;
		track.lastWorld = world;
	}
}
