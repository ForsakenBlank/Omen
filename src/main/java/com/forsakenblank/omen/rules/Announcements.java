package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Things that everyone hears about. */
final class Announcements {
	private static final int FADE = 10;
	private static final int STAY = 70;

	private Announcements() {
	}

	/** In chat, with a sound. */
	static void send(OmenServer omen, Component text, SoundEvent sound, float volume) {
		omen.server.getPlayerList().broadcastSystemMessage(text, false);
		omen.server.getPlayerList().getPlayers().forEach(player -> play(player, sound, volume, 1));
	}

	/** Large, in the middle of the screen. */
	static void title(OmenServer omen, Component title, Component under, SoundEvent sound, float pitch) {
		for (ServerPlayer player : omen.server.getPlayerList().getPlayers()) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(FADE, STAY, FADE));
			player.connection.send(new ClientboundSetSubtitleTextPacket(under));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
			play(player, sound, 1, pitch);
		}
	}

	/** Only for this player, wherever they are. */
	private static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.connection.send(new ClientboundSoundEntityPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.MASTER, player, volume, pitch, player.getRandom().nextLong()));
	}
}
