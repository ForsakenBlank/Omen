package com.forsakenblank.omen.features.secondwind;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

/** A hit that would kill leaves half a heart instead. A totem comes first, so this is only used when there is none. */
public final class SecondWind extends Trait {
	/** This level and up also gives speed. */
	private static final int SPEEDS = 3;
	private static final float HALF_A_HEART = 1;
	private static final int PARTICLES = 40;

	private final Setting<Long> speedTime = this.setting(Setting.of("speed_time", new DurationType(0, TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(4))
		.name("Speed time at level 3")
		.describe("How long the player is faster after being saved. 0 is no speed."));
	private final Setting<Integer> speedStrength = this.setting(Setting.of("speed_strength", new WholeType(1, 10), 2)
		.name("Speed strength at level 3")
		.describe("The level of the speed effect."));

	public SecondWind() {
		super(FeatureInfo.of("second_wind", "Second Wind", Items.TOTEM_OF_UNDYING)
			.describe("A hit that would kill you leaves half a heart, once in a while. Higher levels are ready again sooner, and 3 also makes you faster for a moment.")
			.levels(3, 3)
			.cooldowns(TimeUnit.MINUTES.toMillis(10), TimeUnit.MINUTES.toMillis(7), TimeUnit.MINUTES.toMillis(5)), true);
	}

	/** Gives false when the player dies after all. The void and {@code /kill} cannot be stopped, the same as with a totem. */
	public boolean save(ServerPlayer player, DamageSource source) {
		OmenServer omen = OmenServer.get();
		return omen != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && omen.features.tryOnce(player, this);
	}

	@Override
	protected void triggered(Activation activation) {
		ServerPlayer player = activation.player();
		player.setHealth(HALF_A_HEART);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1, 1);
		player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY(0.5), player.getZ(), PARTICLES, 0.4, 0.6, 0.4, 0.3);
		long time = activation.setting(this.speedTime);

		if (activation.level() >= SPEEDS && time > 0) {
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, MovementService.ticks(time), activation.setting(this.speedStrength) - 1));
		}

		player.displayClientMessage(Text.tr("second_wind.saved", "Second Wind saved you."), true);
	}
}
