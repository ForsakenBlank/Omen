package com.forsakenblank.omen.features.replay;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Seeing the last seconds before a death again. Everyone has it for their own, and admins can see those of others. */
public final class DeathReplay extends Tool {
	private static final FeatureOption<ReplayAction> ACTION = new FeatureOption<>("replay_action", "Player, or what to do", ReplayActionType.INSTANCE, false);

	final Setting<Boolean> records = this.setting(Setting.of("record", BooleanType.INSTANCE, true)
		.name("Record deaths")
		.describe("Remembers the last moments of everyone, so that they can be watched after a death. Off costs nothing at all.")
		.gameWide());
	final Setting<Integer> seconds = this.setting(Setting.of("seconds", new WholeType(3, 60), 10)
		.name("Seconds before the death")
		.describe("How much of the time before a death is shown.")
		.gameWide());

	public DeathReplay() {
		super(FeatureInfo.of("death_replay", "Death replay", Items.RECOVERY_COMPASS)
			.describe("Watch the last seconds before your last death, with a ghost figure that only you can see.")
			.command("replay")
			.option(ACTION)
			.forEveryone());
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		return ReplayActionType.suggest(builder, omen.replays.visible(player).stream().map(Replay::name));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		ReplayService service = activation.omen().replays;

		switch (activation.options().get(ACTION)) {
			case ReplayAction.Watch watch -> service.watch(activation, watch.name());
			case ReplayAction.ShowAll all -> showAll(activation);
			case ReplayAction.Stop stop -> {
				if (!activation.omen().spectate.stop(activation.player(), null)) {
					throw new RefusedException(Text.tr("replay.not_watching", "You are not watching a replay."));
				}
			}
			case null -> service.watch(activation, null);
		}
	}

	private static void showAll(Activation activation) {
		ServerPlayer viewer = activation.player();
		List<Replay> replays = activation.omen().replays.visible(viewer);

		if (replays.isEmpty()) {
			viewer.sendSystemMessage(Text.tr("replay.empty", "There are no deaths to watch yet."));
			return;
		}

		viewer.sendSystemMessage(Text.title(Text.tr("replay.list", "Deaths you can watch")));

		for (Replay replay : replays) {
			viewer.sendSystemMessage(Component.literal("- ")
				.append(Text.clickable(Text.value(replay.name()), "/omen use death_replay " + ReplayActionType.watch(replay.name()), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.tr("replay.ago", ", %s ago", DurationType.secondsLeft(System.currentTimeMillis() - replay.time())))));
		}
	}
}
