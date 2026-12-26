package com.forsakenblank.omen.features.silence;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** Stays on until the next hit on a player, who then cannot use any ability for a while. Traits are not abilities. */
public final class Silence extends Ability {
	private final List<Setting<Long>> times = List.of(this.time(1, 5), this.time(2, 10), this.time(3, 15));
	private final Setting<Boolean> endsAbilities = this.setting(Setting.of("ends_abilities", BooleanType.INSTANCE, false)
		.name("Also ends abilities")
		.describe("The abilities that the target has on are turned off too."));

	public Silence() {
		super(FeatureInfo.of("silence", "Silence", Items.ECHO_SHARD)
			.describe("The next player you hit cannot use any ability for a while. Higher levels last longer.")
			.levels(3, 3)
			.command("silence"), true);
	}

	private Setting<Long> time(int level, int seconds) {
		return this.setting(Setting.of("time_" + level, new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(seconds))
			.name("Silence time at level " + level)
			.describe("How long the target cannot use abilities."));
	}

	@Override
	protected void start(Activation activation) {
		// It waits for the next hit.
	}

	/** Call this while the game starts. */
	public void registerRules() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
			if (taken > 0) {
				this.hit(victim, source);
			}
		});
	}

	/** Only hits by hand count. Arrows and thorns touch nobody. */
	private void hit(LivingEntity victim, DamageSource source) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !(source.getDirectEntity() instanceof ServerPlayer player) || player == victim || source.is(DamageTypes.THORNS)
			// Other bots use no abilities.
			|| !(victim instanceof ServerPlayer target) || BotService.isBot(target) && !(BotService.life(target) instanceof Dummy)) {
			return;
		}

		Activation waiting = omen.features.active(player.getUUID(), this);

		if (waiting == null) {
			return;
		}

		if (omen.permissions.isOwner(target.getUUID())) {
			player.displayClientMessage(Text.bad(Text.tr("silence.owner", "The owner cannot be silenced.")), true);
			return;
		}

		omen.silence.silence(target, waiting.setting(this.times.get(waiting.level() - 1)), waiting.setting(this.endsAbilities));
		omen.features.stop(waiting, StopReason.USED_UP);
	}
}
