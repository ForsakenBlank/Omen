package com.forsakenblank.omen.features.mobcommand;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** ABL-18: hostile mobs near the user leave them alone, and attack whoever the user attacks. The mobs are in {@link Pack}. */
public final class MobCommand extends Ability {
	private final List<Setting<Integer>> ranges = List.of(this.range(1, 8), this.range(2, 16), this.range(3, 32));
	private final List<Setting<Integer>> counts = List.of(this.count(1, 5), this.count(2, 10), this.count(3, 20));
	private final List<Setting<Long>> times = List.of(this.time(1, 20), this.time(2, 40), this.time(3, 60));

	public MobCommand() {
		super(FeatureInfo.of("mob_command", "Mob Command", Items.CARVED_PUMPKIN)
			.describe("Hostile mobs near you leave you and your team alone, and attack whoever you attack. Level 3 also works on the Warden.")
			.levels(3, 3)
			.command("mobcommand"), true);
	}

	private Setting<Integer> range(int level, int blocks) {
		return this.setting(Setting.of("range_" + level, new WholeType(1, 64), blocks)
			.name("Range at level " + level)
			.describe("How many blocks away mobs can be to join."));
	}

	private Setting<Integer> count(int level, int mobs) {
		return this.setting(Setting.of("mobs_" + level, new WholeType(1, 100), mobs)
			.name("Mobs at level " + level)
			.describe("How many mobs obey at once. Others join when there is room again."));
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Time at level " + level)
			.describe("How long the mobs obey."));
	}

	@Override
	protected long ownTime(Activation activation) {
		return activation.setting(this.times.get(activation.level() - 1));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}
	}

	@Override
	protected void start(Activation activation) {
		OmenServer omen = activation.omen();
		ServerPlayer player = activation.player();

		// It goes on after leaving the End.
		if (omen.areas.of(Pack.class, player.getUUID()).isEmpty()) {
			int level = activation.level() - 1;
			omen.areas.add(new Pack(activation, player.level(), player.position(), activation.setting(this.ranges.get(level)), activation.setting(this.counts.get(level))));
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		if (reason != StopReason.RESPAWNED) {
			OmenServer omen = activation.omen();
			omen.areas.of(Pack.class, activation.player().getUUID()).forEach(pack -> omen.areas.end(pack, Area.End.TAKEN));
		}
	}
}
