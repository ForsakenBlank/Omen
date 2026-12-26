package com.forsakenblank.omen.net;

import com.forsakenblank.omen.command.MoveCommands;
import com.forsakenblank.omen.command.PresetCommands;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.moderation.FreezeService;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.ViewPayload;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;

/** Registers every payload, and the server's side of receiving them. */
public final class OmenNetworking {
	private static final RateLimiter USE_LIMIT = new RateLimiter(20, 10);
	private static final RateLimiter RUN_LIMIT = new RateLimiter(20, 5);
	private static final RateLimiter WATCH_LIMIT = new RateLimiter(20, 5);
	private static final RateLimiter FILE_LIMIT = new RateLimiter(5, 1);
	/** Two for every tick is more than anyone needs. The burst is for connections that stood still for a moment. */
	private static final RateLimiter MOVE_LIMIT = new RateLimiter(200, 40);

	private OmenNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.configurationS2C().register(HelloPayload.TYPE, HelloPayload.CODEC);
		PayloadTypeRegistry.configurationC2S().register(HelloPayload.TYPE, HelloPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(AccessPayload.TYPE, AccessPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ActivityPayload.TYPE, ActivityPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ConsolePayload.TYPE, ConsolePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenPayload.TYPE, OpenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GiftPayload.TYPE, GiftPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(InspectPayload.TYPE, InspectPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(LetGoPayload.TYPE, LetGoPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(XSensePayload.TYPE, XSensePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TrackerPayload.TYPE, TrackerPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ArenaBoxPayload.TYPE, ArenaBoxPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SmokePayload.TYPE, SmokePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SightPayload.TYPE, SightPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpectatePayload.TYPE, SpectatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PossessPayload.TYPE, PossessPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PossessPlacePayload.TYPE, PossessPlacePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PossessPushPayload.TYPE, PossessPushPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PossessWaitPayload.TYPE, PossessWaitPayload.CODEC);
		PayloadTypeRegistry.playS2C().registerLarge(PreviewPayload.TYPE, PreviewPayload.CODEC, ViewPayload.MAX_SIZE);
		PayloadTypeRegistry.playS2C().registerLarge(ViewPayload.TYPE, ViewPayload.CODEC, ViewPayload.MAX_SIZE);
		PayloadTypeRegistry.playS2C().registerLarge(SharedFilePayload.TYPE, SharedFilePayload.CODEC, SharedFilePayload.MAX_SIZE);
		PayloadTypeRegistry.playC2S().register(UsePayload.TYPE, UsePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MovePayload.TYPE, MovePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PossessMovePayload.TYPE, PossessMovePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PossessActPayload.TYPE, PossessActPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(RunPayload.TYPE, RunPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(WatchPayload.TYPE, WatchPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ExportPayload.TYPE, ExportPayload.CODEC);
		PayloadTypeRegistry.playC2S().registerLarge(SharedFilePayload.TYPE, SharedFilePayload.CODEC, SharedFilePayload.MAX_SIZE);

		ServerConfigurationConnectionEvents.CONFIGURE.register((connection, server) -> {
			OmenServer omen = OmenServer.get();

			if (omen != null) {
				omen.handshake.joining(connection);
			}
		});
		ServerConfigurationNetworking.registerGlobalReceiver(HelloPayload.TYPE, (payload, context) -> {
			OmenServer omen = OmenServer.get();

			if (omen != null) {
				omen.handshake.answered(context.networkHandler(), payload);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(UsePayload.TYPE, (payload, context) -> use(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(MovePayload.TYPE, (payload, context) -> move(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(PossessMovePayload.TYPE, (payload, context) -> moveMob(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(PossessActPayload.TYPE, (payload, context) -> clickAsMob(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(RunPayload.TYPE, (payload, context) -> run(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(WatchPayload.TYPE, (payload, context) -> watch(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(ExportPayload.TYPE, (payload, context) -> export(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SharedFilePayload.TYPE, (payload, context) -> importFile(context.player(), payload));
		ServerPlayerEvents.LEAVE.register(player -> {
			USE_LIMIT.forget(player.getUUID());
			MOVE_LIMIT.forget(player.getUUID());
			RUN_LIMIT.forget(player.getUUID());
			WATCH_LIMIT.forget(player.getUUID());
			FILE_LIMIT.forget(player.getUUID());
		});
	}

	/** Goes through exactly the same checks as the command. */
	private static void use(ServerPlayer player, UsePayload payload) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !USE_LIMIT.allow(player.getUUID())) {
			return;
		}

		try {
			omen.features.use(player, FeatureRegistry.require(payload.feature()), payload.level(), payload.options());
		} catch (RefusedException e) {
			player.sendSystemMessage(Text.bad(e.reason()));
		}
	}

	private static void move(ServerPlayer player, MovePayload payload) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.movement.received(player, payload, !MOVE_LIMIT.allow(player.getUUID()));
		}
	}

	/** What does not get through here is made up for by the next one. */
	private static void moveMob(ServerPlayer player, PossessMovePayload payload) {
		OmenServer omen = OmenServer.get();

		if (omen != null && payload.isPossible() && MOVE_LIMIT.allow(player.getUUID())) {
			omen.possess.moved(player, payload);
		}
	}

	private static void clickAsMob(ServerPlayer player, PossessActPayload payload) {
		OmenServer omen = OmenServer.get();

		if (omen != null && payload.isPossible() && USE_LIMIT.allow(player.getUUID())) {
			omen.possess.clicked(player, payload);
		}
	}

	private static void run(ServerPlayer player, RunPayload payload) {
		OmenServer omen = OmenServer.get();

		// The same characters that Minecraft refuses in chat.
		if (omen == null || !payload.command().codePoints().allMatch(StringUtil::isAllowedChatCharacter)) {
			return;
		}

		if (RUN_LIMIT.allow(player.getUUID())) {
			omen.console.run(player, payload.command());
		} else {
			omen.console.answer(player, () -> player.sendSystemMessage(tooFast()));
		}
	}

	private static Component tooFast() {
		return Text.bad(Text.tr("console.too_fast", "That was too fast. Wait a moment and try again."));
	}

	private static void watch(ServerPlayer player, WatchPayload payload) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return;
		}

		// Closing something is always allowed.
		if (payload.kind() == WatchPayload.Kind.NOTHING || WATCH_LIMIT.allow(player.getUUID())) {
			omen.views.watch(player, payload);
		} else {
			omen.views.forget(player.getUUID());
			ServerPlayNetworking.send(player, new ViewPayload(payload.request(), new View.Refused(tooFast())));
		}
	}

	private static void export(ServerPlayer player, ExportPayload payload) {
		withFile(player, payload.folder(), omen -> {
			Actor actor = Actor.of(player);
			String text = switch (payload.folder()) {
				case PRESETS -> omen.presets.export(actor, omen.presets.require(payload.id()));
				case MOVES -> omen.moves.saved.export(actor, omen.moves.saved.require(payload.id()));
			};
			ServerPlayNetworking.send(player, new SharedFilePayload(payload.folder(), payload.id(), text));
		});
	}

	private static void importFile(ServerPlayer player, SharedFilePayload payload) {
		withFile(player, payload.folder(), omen -> {
			Actor actor = Actor.of(player);

			switch (payload.folder()) {
				case PRESETS -> PresetCommands.imported(omen.presets.importText(actor, payload.text()), player::sendSystemMessage);
				case MOVES -> MoveCommands.imported(omen, omen.moves.saved.importText(actor, payload.text()), player::sendSystemMessage);
			}
		});
	}

	@FunctionalInterface
	private interface FileAction {
		void run(OmenServer omen) throws RefusedException;
	}

	/** Answers in the console, like a command. */
	private static void withFile(ServerPlayer player, ShareFolder folder, FileAction action) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return;
		}

		omen.console.answer(player, () -> {
			if (FreezeService.isFrozen(player)) {
				player.sendSystemMessage(Text.bad(FreezeService.message()));
				return;
			}

			if (!FILE_LIMIT.allow(player.getUUID())) {
				player.sendSystemMessage(tooFast());
				return;
			}

			try {
				omen.permissions.require(Actor.of(player), folder == ShareFolder.MOVES ? AdminTool.MOVES : AdminTool.PRESETS);
				action.run(omen);
			} catch (RefusedException e) {
				player.sendSystemMessage(Text.bad(e.reason()));
			}
		});
	}
}
