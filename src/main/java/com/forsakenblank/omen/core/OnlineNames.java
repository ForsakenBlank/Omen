package com.forsakenblank.omen.core;

import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The names of players who are online, for suggestions. Those are made on the server for commands, and on the client in the UI. */
public final class OnlineNames {
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{1,16}");
	private static Supplier<Stream<String>> client = Stream::empty;

	private OnlineNames() {
	}

	/** Called while the game starts, on clients only. */
	public static void setClient(Supplier<Stream<String>> names) {
		client = names;
	}

	/** Suggestions of the server lose the names that the player may not know on their way out. */
	public static Stream<String> get() {
		OmenServer omen = OmenServer.get();
		return omen != null && omen.server.isSameThread()
			? omen.server.getPlayerList().getPlayers().stream().map(player -> player.getGameProfile().name())
			: client.get();
	}

	/** If a Minecraft account can have this name. */
	public static boolean isValid(String name) {
		return VALID.matcher(name).matches();
	}
}
