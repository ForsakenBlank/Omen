package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.SpectatePayload;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** The player that is watched right now, as the server last told it. */
public final class SpectateView {
	private static SpectatePayload.@Nullable Watched watched;
	private static ActivityPayload activity = SpectatePayload.NO_ACTIVITY;
	private static long received;
	private static int ticks;

	private SpectateView() {
	}

	public static void received(SpectatePayload payload) {
		watched = payload.watched().orElse(null);
		ActivityPayload next = watched == null ? SpectatePayload.NO_ACTIVITY : watched.activity();

		// What is left of it only counts from when it was worked out.
		if (!next.equals(activity)) {
			activity = next;
			received = Util.getMillis();
			ticks = 0;
		}
	}

	public static void clear() {
		received(SpectatePayload.NOTHING);
	}

	public static void tick(Minecraft minecraft) {
		if (!minecraft.isPaused()) {
			ticks++;
		}
	}

	/** Null when nobody is watched. */
	public static SpectatePayload.@Nullable Watched watched() {
		return watched;
	}

	/** How a feature of the watched player is doing. */
	public static ClientState.Status status(Feature feature) {
		return ClientState.status(feature, activity, Util.getMillis() - received, ticks, null);
	}
}
