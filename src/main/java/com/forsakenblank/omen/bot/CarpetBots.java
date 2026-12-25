package com.forsakenblank.omen.bot;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import carpet.patches.EntityPlayerMPFake;
import carpet.patches.FakeClientConnection;
import carpet.patches.NetHandlerPlayServerFake;

import com.mojang.authlib.GameProfile;

import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;

/**
 * The only class that uses Carpet. Without Carpet it cannot be loaded, so only {@link BotService} may touch it.
 *
 * <p>Carpet's own way of making a bot looks up a real account and lets it join like a player. This makes the same body
 * without that.
 */
final class CarpetBots implements BotMaker {
	@Override
	public ServerPlayer make(ServerLevel level, GameProfile profile, ClientInformation looks) {
		MinecraftServer server = level.getServer();
		EntityPlayerMPFake body = EntityPlayerMPFake.respawnFake(server, level, profile, looks);
		// Puts itself in the body.
		new NetHandlerPlayServerFake(server, new FakeClientConnection(PacketFlow.SERVERBOUND), body, CommonListenerCookie.createInitial(profile, false));
		return body;
	}

	@Override
	public void steer(ServerPlayer body, float forward, float left, boolean sneaking, boolean sprinting) {
		EntityPlayerActionPack keys = ((ServerPlayerInterface) body).getActionPack();
		keys.setForward(forward);
		keys.setStrafing(left);
		keys.setSneaking(sneaking);
		boolean runs = sprinting && !sneaking;

		// Every call changes the attribute for speed, and everyone hears of that.
		if (body.isSprinting() != runs) {
			keys.setSprinting(runs);
		}
	}
}
