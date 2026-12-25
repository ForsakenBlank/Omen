package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.ViewPayload;
import com.forsakenblank.omen.net.view.WatchPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;

import org.jspecify.annotations.Nullable;

/** What the page that is open shows about the server. The server sends it again every time it changes. */
public final class Watching {
	private static int request;
	private static @Nullable View view;

	private Watching() {
	}

	/** Asks for something else from now on. */
	public static void watch(WatchPayload.Kind kind, String target, int page) {
		view = null;
		request++;

		// A preview never asks the server, which would answer with what this player may see.
		if (ClientState.previewing() && kind != WatchPayload.Kind.NOTHING) {
			return;
		}

		if (ClientState.connected() && Minecraft.getInstance().getConnection() != null) {
			ClientPlayNetworking.send(new WatchPayload(request, kind, target, page));
		}
	}

	public static void stop() {
		watch(WatchPayload.Kind.NOTHING, "", 1);
	}

	/** Null until the server has answered. A new object every time something in it changed. */
	public static @Nullable View view() {
		return view;
	}

	public static void received(ViewPayload payload) {
		// An answer to what was open before can still come in.
		if (payload.request() == request) {
			view = payload.view();
		}
	}
}
