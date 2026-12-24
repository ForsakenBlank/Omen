package com.forsakenblank.omen.client;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.hud.OmenHud;
import com.forsakenblank.omen.client.net.ClientNetworking;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class OmenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientData.load();
		OmenKeys.register();
		ClientNetworking.register();
		Console.register();
		OmenHud.register();
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			OmenKeys.tick(minecraft);
			ClientState.tick(minecraft);
			ClientData.tick();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> ClientData.close());
	}
}
