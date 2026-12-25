package com.forsakenblank.omen.client.state;

import com.forsakenblank.omen.identity.NameSettings;

import java.util.Comparator;
import java.util.List;

import com.mojang.authlib.GameProfile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/** The players in the player list. Hidden players are not in here, because the server does not tell about them, and neither are bots. */
public final class OnlinePlayers {
	private OnlinePlayers() {
	}

	public static List<GameProfile> all() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection == null ? List.of() : connection.getListedOnlinePlayers().stream()
			.map(PlayerInfo::getProfile)
			.filter(profile -> !profile.name().equals(NameSettings.ANONYMOUS_NAME))
			.sorted(Comparator.comparing(GameProfile::name, String.CASE_INSENSITIVE_ORDER))
			.toList();
	}
}
