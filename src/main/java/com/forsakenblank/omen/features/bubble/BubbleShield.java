package com.forsakenblank.omen.features.bubble;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/**
 * ABL-15: a dome that stops everything that comes from outside. It stays where it was made, and is there as long as the ability
 * is on. What it stops is decided in {@link BubbleRules}.
 */
public final class BubbleShield extends Ability {
	private final List<Setting<Integer>> sizes = List.of(this.size(1, 3), this.size(2, 4), this.size(3, 5));
	private final List<Setting<Long>> times = List.of(this.time(1, 5), this.time(2, 8), this.time(3, 12));
	private final List<Setting<Integer>> strengths = List.of(this.strength(1, 20), this.strength(2, 40), this.strength(3, 80));
	final Setting<Boolean> letsOut = this.setting(Setting.of("lets_out", BooleanType.INSTANCE, true)
		.name("Attacks go out")
		.describe("If players and mobs inside can hurt someone outside. Attacks between two who are both inside always work."));
	final Setting<Double> heal = this.setting(Setting.of("heal", new DecimalType(0, 20), 1.0)
		.name("Healing")
		.describe("The half hearts that the user and their team get back while they are inside. 0 heals nobody."));
	final Setting<Long> healEvery = this.setting(Setting.of("heal_every", new DurationType(250, TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(2))
		.name("Heals every")
		.describe("How long it takes until they are healed again."));

	public BubbleShield() {
		super(FeatureInfo.of("bubble_shield", "Bubble Shield", Items.HEART_OF_THE_SEA)
			.describe("A dome that stops hits, projectiles, potions and explosions from outside until it bursts. It heals you and your team.")
			.levels(3, 3)
			.command("bubble"), true);
	}

	private Setting<Integer> size(int level, int blocks) {
		return this.setting(Setting.of("radius_" + level, new WholeType(1, 16), blocks)
			.name("Radius at level " + level)
			.describe("How many blocks the dome reaches from its middle."));
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Time at level " + level)
			.describe("How long the dome stays when nothing breaks it."));
	}

	private Setting<Integer> strength(int level, int damage) {
		return this.setting(Setting.of("strength_" + level, new WholeType(1, 10_000), damage)
			.name("Strength at level " + level)
			.describe("How much damage it takes until it bursts, in half hearts. TNT right next to it does about 57."));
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

		// It is still there after leaving the End, and stays where it is.
		if (omen.areas.of(Bubble.class, player.getUUID()).isEmpty()) {
			int level = activation.level() - 1;
			Bubble bubble = new Bubble(activation, player.level(), player.position(), activation.setting(this.sizes.get(level)), activation.setting(this.strengths.get(level)));
			omen.areas.add(bubble);
			bubble.appear();
		}
	}

	@Override
	protected void stop(Activation activation, StopReason reason) {
		if (reason != StopReason.RESPAWNED) {
			OmenServer omen = activation.omen();
			Area.End end = reason == StopReason.USED_UP ? Area.End.USED_UP : reason == StopReason.TIME_LIMIT ? Area.End.TIME : Area.End.TAKEN;
			omen.areas.of(Bubble.class, activation.player().getUUID()).forEach(bubble -> omen.areas.end(bubble, end));
		}
	}
}
