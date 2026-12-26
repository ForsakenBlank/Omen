package com.forsakenblank.omen.features.recall;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.StopReason;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Places one mark, and teleports back to it later. The way there is in {@link RecallService}. */
public final class RecallMark extends Ability {
	private static final FeatureOption<RecallAction> ACTION = new FeatureOption<>("recall_action", "set, or with a player", RecallActionType.INSTANCE, false);
	private static final int ANYWHERE = 3;

	final Setting<Integer> range = this.setting(Setting.of("range_1", new WholeType(1, 1_000_000), 100)
		.name("Distance at level 1")
		.describe("How many blocks away from the mark level 1 can be."));
	final Setting<Long> lasts = this.setting(Setting.of("mark_time", new DurationType(0, TimeUnit.HOURS.toMillis(24)), TimeUnit.MINUTES.toMillis(30))
		.name("Mark time")
		.describe("How long a mark stays. 0 is until a new one is placed."));
	final Setting<Long> warmUp = this.setting(Setting.of("warm_up", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(1))
		.name("Warm up")
		.describe("How long it takes before the teleport happens. Getting hurt ends it. 0 is right away."));
	final Setting<Integer> mateRange = this.setting(Setting.of("teammate_range", new WholeType(1, 64), 5)
		.name("Teammate range")
		.describe("How close a teammate has to be to come along at level 3."));
	final Setting<Long> answerTime = this.setting(Setting.of("answer_time", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(5)), TimeUnit.SECONDS.toMillis(15))
		.name("Time to accept")
		.describe("How long a teammate has to accept coming along."));

	public RecallMark() {
		super(FeatureInfo.of("recall_mark", "Recall Mark", Items.RECOVERY_COMPASS)
			.describe("Set a mark, and teleport back to it. 1: up to 100 blocks. 2: anywhere in the dimension. 3: any dimension, also with a teammate.")
			.levels(3, 3)
			.cooldowns(TimeUnit.SECONDS.toMillis(60), TimeUnit.SECONDS.toMillis(60), TimeUnit.SECONDS.toMillis(60))
			.command("recall")
			.option(ACTION), false);
	}

	/** Placing a mark and asking someone to come along are free. Going back costs. */
	@Override
	protected boolean isFree(Activation activation) {
		return activation.options().get(ACTION) != null;
	}

	@Override
	protected void canActivate(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		OmenServer omen = activation.omen();

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.not_now", "You cannot do that right now."));
		}

		switch (activation.options().get(ACTION)) {
			case RecallAction.Set set -> {
			}
			case RecallAction.With with -> {
				if (activation.level() < ANYWHERE) {
					throw new RefusedException(Text.tr("recall.with_level", "Bringing a teammate needs level 3."));
				}

				// The teammate accepts later, and then the ability is used without the item.
				if (activation.pass() != null) {
					throw new RefusedException(Text.tr("recall.with_item", "An item cannot bring a teammate."));
				}

				omen.recall.requireMark(activation);
				omen.recall.requireMate(activation, with.name());
			}
			case null -> omen.recall.requireWay(activation);
		}
	}

	@Override
	protected void start(Activation activation) {
		OmenServer omen = activation.omen();

		try {
			switch (activation.options().get(ACTION)) {
				case RecallAction.Set set -> omen.recall.set(activation);
				case RecallAction.With with -> omen.recall.ask(activation, omen.recall.requireMate(activation, with.name()));
				case null -> omen.recall.go(activation);
			}
		} catch (RefusedException e) {
			activation.player().displayClientMessage(Text.bad(e.reason()), true);
		}
	}

	/** Dying takes the mark away. */
	@Override
	protected boolean takeBack(OmenServer omen, ServerPlayer player, StopReason reason) {
		if (reason == StopReason.DEATH) {
			omen.recall.clear(player);
		}

		return false;
	}
}
