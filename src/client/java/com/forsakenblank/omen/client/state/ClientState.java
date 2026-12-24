package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.net.AccessPayload;
import com.forsakenblank.omen.net.ActivityPayload;
import com.forsakenblank.omen.net.Handshake;
import com.forsakenblank.omen.net.HelloPayload;

import java.util.List;
import java.util.Map;

import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

/** What the server told this player about themselves. Empty when the server does not have Omen. */
public final class ClientState {
	private static final AccessPayload NO_ACCESS = new AccessPayload(false, List.of(), List.of());
	private static final ActivityPayload NO_ACTIVITY = new ActivityPayload(false, List.of(), Map.of(), List.of());

	private static volatile @Nullable HelloPayload server;
	private static volatile AccessPayload access = NO_ACCESS;
	private static volatile ActivityPayload activity = NO_ACTIVITY;
	private static volatile long activityReceived;

	private ClientState() {
	}

	/** If the server has a version of Omen that works with this one. */
	public static boolean connected() {
		HelloPayload hello = server;
		return hello != null && hello.protocol() == Handshake.PROTOCOL;
	}

	public static AccessPayload access() {
		return access;
	}

	public static ActivityPayload activity() {
		return activity;
	}

	/** Milliseconds since the activity arrived. Take it off the times in there to know what is left now. */
	public static long activityAge() {
		return Util.getMillis() - activityReceived;
	}

	/** Called on the network thread while joining. */
	public static void setServer(HelloPayload hello) {
		server = hello;
	}

	public static void setAccess(AccessPayload payload) {
		access = payload;
	}

	public static void setActivity(ActivityPayload payload) {
		activity = payload;
		activityReceived = Util.getMillis();
	}

	public static void clear() {
		server = null;
		access = NO_ACCESS;
		activity = NO_ACTIVITY;
	}
}
