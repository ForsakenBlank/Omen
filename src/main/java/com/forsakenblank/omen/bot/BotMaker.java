package com.forsakenblank.omen.bot;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What Omen needs from the mod that makes the bodies of bots. */
interface BotMaker {
	/** A body that is not in the world yet. */
	ServerPlayer make(ServerLevel level, GameProfile profile, ClientInformation looks);

	/** What the keys of a player would do. It stays like this until the next call. */
	void steer(ServerPlayer body, float forward, boolean sneaking, boolean sprinting);
}
