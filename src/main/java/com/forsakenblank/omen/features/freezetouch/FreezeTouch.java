package com.forsakenblank.omen.features.freezetouch;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/**
 * Stays on until the next hit, which slows the target and covers it in frost. The frost is Minecraft's own, with more of it
 * than powder snow gives, so that it thaws by itself after the right time. It does not hurt.
 */
public final class FreezeTouch extends Ability {
	/** How much Minecraft thaws in a tick. */
	private static final int THAW = 2;
	private static final int PARTICLES = 30;

	private final List<Setting<Long>> times = List.of(this.time(1, 2), this.time(2, 4), this.time(3, 6));
	private final Setting<Integer> slowness = this.setting(Setting.of("slowness", new WholeType(1, 10), 3)
		.name("Slowness")
		.describe("How much slower the target is. Every step is 15%, so 7 and up is standing still."));

	public FreezeTouch() {
		super(FeatureInfo.of("freeze_touch", "Freeze Touch", Items.POWDER_SNOW_BUCKET)
			.describe("Your next hit slows the target and covers it in frost. Higher levels last longer.")
			.levels(3, 3)
			.command("freezetouch"), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Freeze time at level " + level)
			.describe("How long the target is slow and covered in frost."));
	}

	@Override
	protected void start(Activation activation) {
		// It waits for the next hit.
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !isOwnFrost(victim, source));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
			if (taken > 0) {
				this.hit(victim, source);
			}
		});
	}

	/** Without powder snow, nobody is ever completely frozen for a whole tick, except by this ability. */
	private static boolean isOwnFrost(LivingEntity victim, DamageSource source) {
		return source.is(DamageTypes.FREEZE) && victim.isFullyFrozen() && !victim.isInPowderSnow;
	}

	/** Only hits by hand count. Arrows and thorns touch nobody. */
	private void hit(LivingEntity victim, DamageSource source) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !(source.getDirectEntity() instanceof ServerPlayer player) || player == victim || source.is(DamageTypes.THORNS)) {
			return;
		}

		Activation touch = omen.features.active(player.getUUID(), this);

		if (touch != null) {
			this.freeze(touch, victim);
			omen.features.stop(touch, StopReason.USED_UP);
		}
	}

	private void freeze(Activation activation, LivingEntity victim) {
		int ticks = MovementService.ticks(activation.setting(this.times.get(activation.level() - 1)));
		victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, activation.setting(this.slowness) - 1, false, false, true), activation.player());

		// Leather armour and mobs from cold places keep the frost off, like in powder snow.
		if (victim.canFreeze()) {
			victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + ticks * THAW));
		}

		if (victim.level() instanceof ServerLevel level) {
			level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_HURT_FREEZE, victim.getSoundSource(), 1, 1);
			level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.5), victim.getZ(), PARTICLES,
				victim.getBbWidth() / 2, victim.getBbHeight() / 4, victim.getBbWidth() / 2, 0.05);
		}
	}
}
