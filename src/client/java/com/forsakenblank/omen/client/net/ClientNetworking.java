package com.forsakenblank.omen.client.net;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.HelloPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** The client's side of receiving payloads. */
public final class ClientNetworking {
	private ClientNetworking() {
	}

	public static void register() {
		// Also here, because giving up while joining does not count as leaving a world.
		ClientConfigurationConnectionEvents.INIT.register((handler, client) -> ClientState.clear());
		ClientConfigurationNetworking.registerGlobalReceiver(HelloPayload.TYPE, (payload, context) -> {
			ClientState.setServer(payload);
			context.responseSender().sendPacket(HelloPayload.own());
		});
		ClientPlayNetworking.registerGlobalReceiver(AccessPayload.TYPE, (payload, context) -> ClientState.setAccess(payload));
		ClientPlayNetworking.registerGlobalReceiver(ActivityPayload.TYPE, (payload, context) -> ClientState.setActivity(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clear());
	}
}
