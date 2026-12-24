package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;
import java.util.Objects;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/** Gives players the debuffs of what they use. */
final class Debuffs {
	private static final int MILLISECONDS_PER_TICK = 50;

	private Debuffs() {
	}

	static void apply(OmenServer omen, ServerPlayer player, Feature feature, Debuff.When when) {
		Setting<List<Debuff>> setting = feature.debuffs();

		if (setting == null || !player.isAlive()) {
			return;
		}

		for (Debuff debuff : omen.settings.get(setting, player.getUUID())) {
			if (debuff.when() == when) {
				apply(player, debuff);
			}
		}
	}

	private static void apply(ServerPlayer player, Debuff debuff) {
		switch (debuff.type()) {
			case HUNGER -> LimitService.takeHunger(player, debuff.strength());
			// Never kills. It stops at half a heart.
			case HEALTH -> player.setHealth(Math.max(Math.min(1, player.getHealth()), player.getHealth() - debuff.strength()));
			case XP -> player.giveExperienceLevels(-debuff.strength());
			case ITEM -> LimitService.takeItems(player, Objects.requireNonNull(debuff.item()), debuff.strength());
			case EFFECT -> player.addEffect(new MobEffectInstance(
				BuiltInRegistries.MOB_EFFECT.wrapAsHolder(Objects.requireNonNull(debuff.effect())),
				(int) (debuff.duration() / MILLISECONDS_PER_TICK),
				debuff.strength() - 1));
		}
	}
}
