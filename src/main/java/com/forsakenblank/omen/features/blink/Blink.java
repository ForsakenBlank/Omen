package com.forsakenblank.omen.features.blink;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.movement.TeleportEffects;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** A short teleport the way the player looks. Where it ends is worked out in {@link BlinkPath}. */
public final class Blink extends Ability {
	private static final int THROUGH_WALLS = 3;
	/** Everything within this many blocks is loaded around a player. */
	private static final int FURTHEST = 64;
	/** A blink that goes less far than this is not worth paying for. */
	private static final double SHORTEST = 0.5;

	private final List<Setting<Integer>> distances = List.of(this.distance(1, 5), this.distance(2, 10), this.distance(3, 20));
	private final Setting<Integer> wall = this.setting(Setting.of("wall", new WholeType(0, 16), 2)
		.name("Wall thickness at level 3")
		.describe("Level 3 goes through walls that are up to this many blocks thick. 0 is no walls."));

	public Blink() {
		super(FeatureInfo.of("blink", "Blink", Items.ENDER_PEARL)
			.describe("Teleport the way you look. 1: a short way. 2: further. 3: far, and through thin walls.")
			.levels(3, 3)
			.command("blink"), false);
	}

	private Setting<Integer> distance(int level, int blocks) {
		return this.setting(Setting.of("distance_" + level, new WholeType(1, FURTHEST), blocks)
			.name("Distance at level " + level)
			.describe("How many blocks a blink goes."));
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		Vec3 target = this.target(activation);

		if (target == null) {
			throw new RefusedException(Text.tr("blink.no_room", "There is no room to blink that way."));
		}

		activation.omen().arenas.requireMove(player, player.level(), target);
	}

	private @Nullable Vec3 target(Activation activation) {
		ServerPlayer player = activation.player();
		int distance = activation.setting(this.distances.get(activation.level() - 1));
		int wall = activation.level() >= THROUGH_WALLS ? activation.setting(this.wall) : 0;
		Vec3 target = BlinkPath.find(player, distance, wall);
		return target == null || target.closerThan(player.position(), SHORTEST) ? null : target;
	}

	@Override
	protected void start(Activation activation) {
		ServerPlayer player = activation.player();
		Vec3 target = this.target(activation);

		if (target != null) {
			TeleportEffects.show(player, player.position());
			activation.omen().movement.teleport(player, target, true);
			TeleportEffects.show(player, target);
		}
	}
}
