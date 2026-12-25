package com.forsakenblank.omen.features.lifesteal;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Heals a player with part of the damage they do to others. Every hit that heals is one use. */
public final class Lifesteal extends Trait {
	private static final float PERCENT = 100;

	private final List<Setting<Integer>> parts = List.of(this.part(1, 10), this.part(2, 20), this.part(3, 30));
	private final Setting<Boolean> mobs = this.setting(Setting.of("mobs", BooleanType.INSTANCE, false)
		.name("Also from mobs")
		.describe("Damage done to mobs heals too, and not only damage done to players."));

	public Lifesteal() {
		super(FeatureInfo.of("lifesteal", "Lifesteal", Items.REDSTONE)
			.describe("Heal with part of the damage you do to other players. Higher levels heal more.")
			.levels(3, 3), true);
	}

	private Setting<Integer> part(int level, int percent) {
		return this.setting(Setting.of("part_" + level, new WholeType(0, 100), percent)
			.name("Healing at level " + level)
			.describe("How much of the damage is healed, as a percentage. Never heals above the hearts the player has, or above Max hearts."));
	}

	/** A decoy is not worth anything, so that nobody can heal with their own. */
	private static boolean isPlayer(OmenServer omen, LivingEntity victim) {
		return victim instanceof Player && !omen.decoys.isDecoy(victim);
	}

	/** @param damage the half hearts that the victim lost */
	public void heal(ServerPlayer player, LivingEntity victim, float damage) {
		OmenServer omen = OmenServer.get();

		// Nothing is paid when there is nothing to heal.
		if (omen == null || !player.isAlive() || player.getHealth() >= player.getMaxHealth()) {
			return;
		}

		int level = omen.features.traitLevel(player, this);

		if (level == 0 || !isPlayer(omen, victim) && !omen.settings.get(this.mobs, player.getUUID())) {
			return;
		}

		float healed = damage * omen.settings.get(this.parts.get(level - 1), player.getUUID()) / PERCENT;

		// Setting the health also keeps it under Max hearts.
		if (healed > 0 && omen.features.tryOnce(player, this)) {
			player.heal(healed);
		}
	}
}
