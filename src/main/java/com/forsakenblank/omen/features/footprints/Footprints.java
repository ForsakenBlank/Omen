package com.forsakenblank.omen.features.footprints;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Shows where players walked, with particles that only the user gets. The steps themselves are in {@link FootprintService}. */
public final class Footprints extends Ability {
	private static final long LONGEST = TimeUnit.MINUTES.toMillis(5);
	static final long LONGEST_TICKS = MovementService.ticks(LONGEST);
	/** A particle is there for about this long, so every step gets a new one this often. */
	private static final int AGAIN_AFTER = 10;
	private static final int MOST_PER_TICK = 40;
	private static final float NEW_SIZE = 1;
	private static final float OLD_SIZE = 0.5F;
	private static final double GOLDEN_RATIO = 0.61803398875;

	private final List<Setting<Long>> times = List.of(this.time(1, 30), this.time(2, 120), this.time(3, 300));
	private final Setting<Integer> range = this.setting(Setting.of("range", new WholeType(4, 64), 32)
		.name("Range")
		.describe("How many blocks away footprints can be seen."));
	private final Setting<Integer> colour = this.setting(Setting.of("colour", ColourType.INSTANCE, 0xF2F2F2)
		.name("Colour")
		.describe("The colour of footprints at levels 1 and 2. At level 3 every player has a colour of their own."));

	public Footprints() {
		super(FeatureInfo.of("footprints", "Footprints", Items.LEATHER_BOOTS)
			.describe("See where other players walked. 1: the last 30 seconds. 2: the last 2 minutes. 3: the last 5 minutes, with a colour for every player.")
			.levels(3, 3)
			.command("footprints"), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), LONGEST), TimeUnit.SECONDS.toMillis(seconds))
			.name("Time at level " + level)
			.describe("How old footprints can be."));
	}

	@Override
	protected void start(Activation activation) {
	}

	@Override
	protected void tick(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer viewer = activation.player();
		boolean seesThrough = omen.identity.seesThrough(viewer);
		boolean ownColours = activation.level() == this.levels();
		int range = activation.setting(this.range);
		int plain = activation.setting(this.colour);
		long now = omen.scheduler.now();
		long time = MovementService.ticks(activation.setting(this.times.get(activation.level() - 1)));
		ResourceKey<Level> world = viewer.level().dimension();
		int shown = 0;

		for (Map.Entry<UUID, FootprintService.Track> entry : omen.footprints.tracks().entrySet()) {
			if (entry.getKey().equals(viewer.getUUID())) {
				continue;
			}

			FootprintService.Track track = entry.getValue();

			for (int back = 0; back < track.size() && shown < MOST_PER_TICK; back++) {
				FootprintService.Step step = track.get(back);
				long age = now - step.time();

				if (age > time) {
					break;
				}

				if (track.slot(back) % AGAIN_AFTER != now % AGAIN_AFTER || !step.world().equals(world) || step.unseen() && !seesThrough
					|| !step.place().closerThan(viewer.position(), range)) {
					continue;
				}

				float size = Mth.lerp((float) age / time, NEW_SIZE, OLD_SIZE);
				DustParticleOptions dust = new DustParticleOptions(ownColours ? ofPlayer(step.look()) : plain, size);
				viewer.level().sendParticles(viewer, dust, true, false, step.place().x, step.place().y, step.place().z, 1, 0, 0, 0, 0);
				shown++;
			}
		}
	}

	/** Always the same for the same player. */
	private static int ofPlayer(UUID look) {
		// Neighbouring numbers end up far apart in the colour circle.
		float hue = (float) Mth.positiveModulo(look.hashCode() * GOLDEN_RATIO, 1);
		return Mth.hsvToRgb(hue, 0.8F, 1) & 0xFFFFFF;
	}
}
