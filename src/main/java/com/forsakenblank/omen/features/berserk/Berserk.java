package com.forsakenblank.omen.features.berserk;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/**
 * More damage at lower health. It grows from nothing at the threshold to the full multiplier with no health left. One use is
 * from the first stronger hit until the health is back above the threshold.
 */
public final class Berserk extends Trait {
	private static final float PERCENT = 100;

	private final Setting<Integer> threshold = this.setting(Setting.of("threshold", new WholeType(1, 100), 50)
		.name("Health threshold")
		.describe("Below this percentage of their health, the player does more damage."));
	private final List<Setting<Double>> multipliers = List.of(this.multiplier(1, 1.2), this.multiplier(2, 1.35), this.multiplier(3, 1.5));

	public Berserk() {
		super(FeatureInfo.of("berserk", "Berserk", Items.NETHERITE_AXE)
			.describe("Do more damage the lower your health is. Higher levels get stronger.")
			.levels(3, 3), true);
	}

	private Setting<Double> multiplier(int level, double multiplier) {
		return this.setting(Setting.of("multiplier_" + level, new DecimalType(1, 100), multiplier)
			.name("Damage multiplier at level " + level)
			.describe("How much the damage is multiplied with when there is almost no health left. It grows from 1 at the health threshold."));
	}

	/** The damage of a hit by this player. */
	public float raise(ServerPlayer player, float damage) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !player.isAlive()) {
			return damage;
		}

		int level = omen.features.traitLevel(player, this);
		float missing = level == 0 ? 0 : this.missing(omen, player);

		if (missing <= 0 || !omen.features.isInUse(player, this) && !omen.features.tryTrigger(player, this)) {
			return damage;
		}

		double most = omen.settings.get(this.multipliers.get(level - 1), player.getUUID());
		return (float) (damage * (1 + (most - 1) * missing));
	}

	/** How far the health is below the threshold, from 0 at the threshold to 1 without any health. */
	private float missing(OmenServer omen, ServerPlayer player) {
		float limit = player.getMaxHealth() * omen.settings.get(this.threshold, player.getUUID()) / PERCENT;
		return Math.max(0, 1 - player.getHealth() / limit);
	}

	@Override
	protected void tick(ServerPlayer player, int level) {
		OmenServer omen = OmenServer.get();

		if (omen != null && omen.features.isInUse(player, this) && this.missing(omen, player) <= 0) {
			omen.features.finish(player, this);
		}
	}
}
