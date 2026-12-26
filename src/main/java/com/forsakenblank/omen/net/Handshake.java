package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.ClientMode;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import org.jspecify.annotations.Nullable;

/**
 * Finds out who has Omen on their own game, before they enter the world. Everything about joining happens on the network
 * thread, so what is used there must be safe to use from any thread.
 */
public final class Handshake {
	/** Raise this whenever a payload changes. A client with another number counts as not having Omen. */
	public static final int PROTOCOL = 22;

	private final OmenServer omen;
	private final Map<UUID, HelloPayload> clients = new ConcurrentHashMap<>();
	private volatile ClientMode mode;

	public Handshake(OmenServer omen) {
		this.omen = omen;
		this.mode = omen.settings.get(ServerSettings.CLIENT_MODE);
	}

	/** If this player can use the parts of Omen that run on their own game. */
	public boolean hasOmen(UUID player) {
		HelloPayload hello = this.clients.get(player);
		return hello != null && hello.protocol() == PROTOCOL;
	}

	/** The Omen version on this player's game, or null. */
	public @Nullable String version(UUID player) {
		HelloPayload hello = this.clients.get(player);
		return hello == null ? null : hello.version();
	}

	/** A player is joining. Asks for their version, or kicks them when they need Omen and do not have it. */
	void joining(ServerConfigurationPacketListenerImpl connection) {
		this.clients.remove(connection.getOwner().id());

		if (ServerConfigurationNetworking.canSend(connection, HelloPayload.TYPE)) {
			connection.addTask(new AskVersion());
		} else if (this.mode == ClientMode.EVERYONE) {
			connection.disconnect(missingMessage(null));
		}
	}

	void answered(ServerConfigurationPacketListenerImpl connection, HelloPayload hello) {
		if (this.mode == ClientMode.EVERYONE && hello.protocol() != PROTOCOL) {
			connection.disconnect(missingMessage(hello.version()));
			return;
		}

		this.clients.put(connection.getOwner().id(), hello);
		connection.completeTask(AskVersion.TYPE);
	}

	public void forget(UUID player) {
		this.clients.remove(player);
	}

	/** The setting changed. Players who are online without Omen have to leave when everyone needs it. */
	public void applyMode() {
		this.mode = this.omen.settings.get(ServerSettings.CLIENT_MODE);

		if (this.mode == ClientMode.EVERYONE) {
			for (ServerPlayer player : List.copyOf(this.omen.server.getPlayerList().getPlayers())) {
				if (!this.hasOmen(player.getUUID())) {
					player.connection.disconnect(missingMessage(this.version(player.getUUID())));
				}
			}
		}
	}

	private static Component missingMessage(@Nullable String theirVersion) {
		return theirVersion == null
			? Text.tr("join.missing", "This server needs the Omen mod.\nInstall Fabric, Fabric API and Omen %s for Minecraft 1.21.11, then join again.", Omen.version())
			: Text.tr("join.other_version", "This server needs Omen %s, and you have Omen %s.\nInstall the same version as the server, then join again.", Omen.version(), theirVersion);
	}

	private record AskVersion() implements ConfigurationTask {
		private static final Type TYPE = new Type(HelloPayload.TYPE.id().toString());

		@Override
		public void start(Consumer<Packet<?>> sender) {
			sender.accept(ServerConfigurationNetworking.createS2CPacket(HelloPayload.own()));
		}

		@Override
		public Type type() {
			return TYPE;
		}
	}
}
