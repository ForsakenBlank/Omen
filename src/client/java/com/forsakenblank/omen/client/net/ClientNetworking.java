package com.forsakenblank.omen.client.net;

import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.console.MacroRunner;
import com.forsakenblank.omen.client.hud.TrackerArrow;
import com.forsakenblank.omen.client.movement.ClientMovement;
import com.forsakenblank.omen.client.movement.MobSteering;
import com.forsakenblank.omen.client.state.ArenaBoxView;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.SightView;
import com.forsakenblank.omen.client.state.SmokeView;
import com.forsakenblank.omen.client.state.SpectateView;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.state.XSenseView;
import com.forsakenblank.omen.client.ui.OmenScreen;
import com.forsakenblank.omen.client.ui.page.HistoryScreen;
import com.forsakenblank.omen.client.ui.page.PresetTransfer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.ArenaBoxPayload;
import com.forsakenblank.omen.net.GiftPayload;
import com.forsakenblank.omen.net.HelloPayload;
import com.forsakenblank.omen.net.InspectPayload;
import com.forsakenblank.omen.net.LetGoPayload;
import com.forsakenblank.omen.net.OpenPayload;
import com.forsakenblank.omen.net.PossessPayload;
import com.forsakenblank.omen.net.PossessPlacePayload;
import com.forsakenblank.omen.net.PossessPushPayload;
import com.forsakenblank.omen.net.PossessWaitPayload;
import com.forsakenblank.omen.net.PresetFilePayload;
import com.forsakenblank.omen.net.PreviewPayload;
import com.forsakenblank.omen.net.SpectatePayload;
import com.forsakenblank.omen.net.SightPayload;
import com.forsakenblank.omen.net.SmokePayload;
import com.forsakenblank.omen.net.TrackerPayload;
import com.forsakenblank.omen.net.XSensePayload;
import com.forsakenblank.omen.net.view.ViewPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;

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
		ClientPlayNetworking.registerGlobalReceiver(PreviewPayload.TYPE, (payload, context) -> preview(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(OpenPayload.TYPE, (payload, context) -> open(context.client()));
		ClientPlayNetworking.registerGlobalReceiver(GiftPayload.TYPE, (payload, context) -> askGift(context.client(), payload.name()));
		ClientPlayNetworking.registerGlobalReceiver(InspectPayload.TYPE, (payload, context) -> HistoryScreen.open(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(LetGoPayload.TYPE, (payload, context) -> ClientMovement.refused());
		ClientPlayNetworking.registerGlobalReceiver(XSensePayload.TYPE, (payload, context) -> XSenseView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(ArenaBoxPayload.TYPE, (payload, context) -> ArenaBoxView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(SightPayload.TYPE, (payload, context) -> SightView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(SmokePayload.TYPE, (payload, context) -> SmokeView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(TrackerPayload.TYPE, (payload, context) -> TrackerArrow.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(SpectatePayload.TYPE, (payload, context) -> SpectateView.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(PossessPayload.TYPE, (payload, context) -> MobSteering.received(payload));
		ClientPlayNetworking.registerGlobalReceiver(PossessPlacePayload.TYPE, (payload, context) -> MobSteering.placed(payload));
		ClientPlayNetworking.registerGlobalReceiver(PossessPushPayload.TYPE, (payload, context) -> MobSteering.pushed(payload));
		ClientPlayNetworking.registerGlobalReceiver(PossessWaitPayload.TYPE, (payload, context) -> MobSteering.waits(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientState.clear();
			client.execute(ClientMovement::clear);
			client.execute(XSenseView::clear);
			client.execute(ArenaBoxView::clear);
			client.execute(SightView::clear);
			client.execute(SmokeView::clear);
			client.execute(TrackerArrow::clear);
			client.execute(SpectateView::clear);
			client.execute(MobSteering::clear);
			client.execute(Console::clear);
			client.execute(MacroRunner::clear);
		});
	}

	/** Asks before a life is given away. */
	private static void askGift(Minecraft minecraft, String name) {
		Screen before = minecraft.screen;
		minecraft.setScreen(new ConfirmScreen(yes -> {
			minecraft.setScreen(before);

			if (yes && minecraft.player != null) {
				minecraft.player.connection.sendCommand("omen gift " + name + " confirm");
			}
		}, Text.tr("ui.gift.title", "Gift a life"), Text.tr("lives.gift_ask", "Give one of your lives to %s?", name)));
	}

	/** Shows the screen as someone else sees it. */
	private static void preview(Minecraft minecraft, PreviewPayload payload) {
		// Closing the old screen first, because that ends a preview that is still going.
		minecraft.setScreen(null);
		ClientState.startPreview(payload);
		minecraft.setScreen(new OmenScreen());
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
