package com.forsakenblank.omen.net;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.FeatureRegistry;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/** Registers every payload, and the server's side of receiving them. */
public final class OmenNetworking {
	private static final RateLimiter USE_LIMIT = new RateLimiter(20, 10);

	private OmenNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.configurationS2C().register(HelloPayload.TYPE, HelloPayload.CODEC);
		PayloadTypeRegistry.configurationC2S().register(HelloPayload.TYPE, HelloPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(AccessPayload.TYPE, AccessPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ActivityPayload.TYPE, ActivityPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(UsePayload.TYPE, UsePayload.CODEC);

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
		ServerPlayerEvents.LEAVE.register(player -> USE_LIMIT.forget(player.getUUID()));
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
}
