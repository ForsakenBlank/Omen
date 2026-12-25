package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Watching other players through their eyes. How that works is in {@link SpectateService}. */
public final class Spectate extends Tool {
	private static final FeatureOption<SpectateAction> ACTION = new FeatureOption<>("spectate_action", "Player, or what to do", SpectateActionType.INSTANCE, false);

	public Spectate() {
		super(FeatureInfo.of("spectate", "Spectate", Items.ENDER_EYE)
			.describe("Watch another player through their eyes. Sneaking puts you back exactly as you were. Players without lives always have this.")
			.command("spectate")
			.option(ACTION)
			.withoutLives());
	}

	@Override
	protected CompletableFuture<Suggestions> suggest(OmenServer omen, ServerPlayer player, SuggestionsBuilder builder) {
		// Real names, because the ones that others see are filled in on the way out.
		return SpectateActionType.suggest(builder, omen.spectate.watchable(player).stream().map(target -> target.getGameProfile().name()));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		ServerPlayer player = activation.player();
		SpectateService service = activation.omen().spectate;

		switch (activation.options().get(ACTION)) {
			case SpectateAction.Watch watch -> service.watch(activation, watch.name());
			case SpectateAction.Turn turn -> service.turn(activation, turn.step());
			case SpectateAction.ShowAll all -> showAll(activation);
			case SpectateAction.Stop stop -> {
				if (!service.stop(player, null)) {
					throw new RefusedException(Text.tr("spectate.not_watching", "You are not watching anyone."));
				}
			}
			case null -> {
				if (!service.stop(player, null)) {
					showAll(activation);
				}
			}
		}
	}

	private static void showAll(Activation activation) {
		ServerPlayer viewer = activation.player();
		SpectateService service = activation.omen().spectate;
		List<ServerPlayer> players = service.watchable(viewer);

		if (players.isEmpty()) {
			viewer.sendSystemMessage(Text.tr("spectate.nobody_here", "There is nobody you can watch right now."));
			return;
		}

		viewer.sendSystemMessage(Text.title(Text.tr("spectate.list", "Players you can watch")));

		for (ServerPlayer player : players) {
			String name = service.nameFor(viewer, player);
			viewer.sendSystemMessage(Component.literal("- ").append(
				Text.clickable(Text.value(name), "/omen use spectate " + SpectateActionType.watch(name), Text.tr("click.type", "Click to type this command"))));
		}
	}
}
