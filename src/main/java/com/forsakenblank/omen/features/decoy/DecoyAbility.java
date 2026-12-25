package com.forsakenblank.omen.features.decoy;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Leaves a copy of the player behind. The copies themselves are in {@link DecoyService}. */
public final class DecoyAbility extends Ability {
	final Setting<Long> lasts = this.setting(Setting.of("lasts", new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(30))
		.name("Lasts")
		.describe("How long a decoy stays before it turns into smoke. 0 is until something else ends it."));
	final Setting<Integer> most = this.setting(Setting.of("at_once", new WholeType(1, 10), 1)
		.name("At once")
		.describe("How many decoys someone can have at the same time. The oldest one makes room for a new one."));
	final Setting<Integer> health = this.setting(Setting.of("health", new WholeType(1, 200), 16)
		.name("Health")
		.describe("The half hearts of a decoy. Its armour is only for show, so a normal sword needs about three hits for 16."));
	final Setting<Double> damage = this.setting(Setting.of("damage", new DecimalType(0, 20), 2.0)
		.name("Damage at level 3")
		.describe("The half hearts that a hit of a level 3 decoy takes. A critical hit takes half as much more."));

	public DecoyAbility() {
		super(FeatureInfo.of("decoy", "Decoy", Items.ARMOR_STAND)
			.describe("Leave a copy of yourself behind. 1: it stands still. 2: it walks around. 3: it fights, badly.")
			.levels(3, 3)
			.command("decoy"), false);
	}

	/** Call this while the game starts. */
	public void registerRules() {
		DecoyService.register();
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		if (activation.level() == this.levels()) {
			BotService.requireAvailable();
		}
	}

	@Override
	protected void start(Activation activation) {
		try {
			activation.omen().decoys.add(activation);
		} catch (RefusedException e) {
			activation.player().sendSystemMessage(Text.bad(e.reason()));
		}
	}

	@Override
	protected boolean takeBack(OmenServer omen, ServerPlayer player, StopReason reason) {
		return omen.decoys.burstAll(player.getUUID()) > 0;
	}
}
