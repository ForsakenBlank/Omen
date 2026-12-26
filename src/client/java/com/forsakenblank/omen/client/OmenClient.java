package com.forsakenblank.omen.client;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.hud.OmenHud;
import com.forsakenblank.omen.client.hud.TrackerArrow;
import com.forsakenblank.omen.client.movement.ClientMovement;
import com.forsakenblank.omen.client.movement.MobSteering;
import com.forsakenblank.omen.client.net.ClientNetworking;
import com.forsakenblank.omen.client.state.ArenaBoxView;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.OnlinePlayers;
import com.forsakenblank.omen.client.state.SightView;
import com.forsakenblank.omen.client.state.SpectateView;
import com.forsakenblank.omen.client.state.XSenseView;
import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.waterwalker.WaterWalker;
import com.forsakenblank.omen.identity.OwnLook;

import com.mojang.authlib.GameProfile;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class OmenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientData.load();
		OnlineNames.setClient(() -> OnlinePlayers.all().stream().map(GameProfile::name));
		OwnLook.setClient(() -> ClientState.ownStatus(Features.CLOAK).level(), () -> ClientState.ownStatus(Features.SILENT_STEP).level());
		WaterWalker.setClient(ClientMovement::waterLevel);
		OmenKeys.register();
		ClientNetworking.register();
		Console.register();
		OmenHud.register();
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			OmenKeys.tick(minecraft);
			KeyBinds.tick(minecraft);
			MacroRunner.tick(minecraft);
			ClientState.tick(minecraft);
			XSenseView.tick(minecraft);
			ArenaBoxView.tick(minecraft);
			SightView.tick(minecraft);
			SpectateView.tick(minecraft);
			MobSteering.tick(minecraft);
			TrackerArrow.tick();
			ClientData.tick();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> ClientData.close());
	}
}
