package com.forsakenblank.omen;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.command.OmenCommands;
import com.forsakenblank.omen.core.OmenLifecycle;
import com.forsakenblank.omen.core.OwnerIds;
import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.event.arena.ArenaRules;
import com.forsakenblank.omen.event.snapshot.Snapshots;
import com.forsakenblank.omen.event.team.TeamChat;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.spectate.DeadRules;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.items.ItemClicks;
import com.forsakenblank.omen.lives.GhostRules;
import com.forsakenblank.omen.moderation.AdminChat;
import com.forsakenblank.omen.moderation.FreezeRules;
import com.forsakenblank.omen.moderation.Punishments;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;
import com.forsakenblank.omen.moderation.blocks.Inspector;
import com.forsakenblank.omen.moves.Moves;
import com.forsakenblank.omen.net.OmenNetworking;
import com.forsakenblank.omen.null_army.NullArmy;
import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.tracking.ItemTracker;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Omen implements ModInitializer {
	public static final String MOD_ID = "omen";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		OwnerIds.check();
		ServerSettings.register();
		// First, so that looking something up never changes a block.
		Inspector.register();
		ArenaRules.register();
		FreezeRules.register();
		Features.register();
		BotService.register();
		GhostRules.register();
		DeadRules.register();
		SpectateService.register();
		// Before Minecraft or a rule about a vanilla item gets to see the click.
		ItemClicks.register();
		Mechanics.register();
		Attacks.register();
		ItemTracker.register();
		// After everything that can refuse a hit.
		NullArmy.register();
		Moves.register();
		Punishments.register();
		AdminChat.register();
		TeamChat.register();
		Snapshots.register();
		BlockWatcher.register();
		OmenNetworking.register();
		OmenLifecycle.register();
		OmenCommands.register();
		LOGGER.info("Omen {} loaded", version());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static String version() {
		return FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}
}
