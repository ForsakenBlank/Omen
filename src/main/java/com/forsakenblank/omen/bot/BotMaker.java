package com.forsakenblank.omen.bot;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What Omen needs from the mod that makes the bodies of bots. */
interface BotMaker {
	/** A body that is not in the world yet. */
	ServerPlayer make(ServerLevel level, GameProfile profile, ClientInformation looks);

	/**
	 * What the keys of a player would do. It stays like this until the next call.
	 *
	 * @param forward 1 for forward and -1 for back
	 * @param left    1 for left and -1 for right
	 */
	void steer(ServerPlayer body, float forward, float left, boolean sneaking, boolean sprinting);
}
