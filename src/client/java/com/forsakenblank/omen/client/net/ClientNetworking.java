package com.forsakenblank.omen.client.net;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.hud.TrackerArrow;
import com.forsakenblank.omen.client.movement.ClientMovement;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.state.XSenseView;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.page.PresetTransfer;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.HelloPayload;
import com.forsakenblank.omen.net.LetGoPayload;
import com.forsakenblank.omen.net.OpenPayload;
import com.forsakenblank.omen.net.PresetFilePayload;
import com.forsakenblank.omen.net.TrackerPayload;
import com.forsakenblank.omen.net.XSensePayload;
import com.forsakenblank.omen.net.view.ViewPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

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
		ClientPlayNetworking.registerGlobalReceiver(ViewPayload.TYPE, (payload, context) -> Watching.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(PresetFilePayload.TYPE, (payload, context) -> PresetTransfer.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(OpenPayload.TYPE, (payload, context) -> open(context.client()));
		ClientPlayNetworking.registerGlobalReceiver(LetGoPayload.TYPE, (payload, context) -> ClientMovement.refused());
		ClientPlayNetworking.registerGlobalReceiver(XSensePayload.TYPE, (payload, context) -> XSenseView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(TrackerPayload.TYPE, (payload, context) -> TrackerArrow.received(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientState.clear();
			client.execute(ClientMovement::clear);
			client.execute(XSenseView::clear);
			client.execute(TrackerArrow::clear);
			client.execute(Console::clear);
		});
	}

	/** The player typed {@code /omen}. That also works inside the Omen screen. */
	private static void open(Minecraft minecraft) {
		if (minecraft.screen instanceof OmenScreen screen) {
			screen.showHome();
		} else {
			minecraft.setScreen(new OmenScreen());
		}
	}
}
