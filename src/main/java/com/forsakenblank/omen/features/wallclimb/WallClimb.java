package com.forsakenblank.omen.features.wallclimb;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Climbing walls by walking into them. One use is from the first hold until the player is on the ground again. */
public final class WallClimb extends Trait {
	/** At this level, crouching hangs still. */
	public static final int HANGS = 3;

	private final List<Setting<Long>> times = List.of(this.time(1, 2), this.time(2, 5), this.time(3, 0));

	public WallClimb() {
		super(FeatureInfo.of("wall_climb", "Wall Climb", Items.VINE)
			.describe("Climb any wall by walking into it. 1: for a short time. 2: longer. 3: without end, and crouch to hang still. The time comes back on the ground.")
			.levels(3, 3)
			.needsClient(), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Climbing time at level " + level)
			.describe("How long the player can climb before touching the ground again. 0 is no limit."));
	}

	/** How long someone with this level can climb, in milliseconds. 0 is no limit. */
	public Setting<Long> time(int level) {
		return this.times.get(level - 1);
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		activation.omen().movement.requireClimb(activation.player(), activation.setting(this.time(activation.level())));
	}

	@Override
	protected void triggered(Activation activation) {
		activation.omen().movement.grabbed(activation.player());
	}

	@Override
	protected boolean busy(ServerPlayer player) {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.movement.isOnWall(player);
	}

	@Override
	protected void interrupted(ServerPlayer player) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.movement.letGo(player);
		}
	}
}
