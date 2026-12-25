package com.forsakenblank.omen.messages;

import com.forsakenblank.omen.core.OmenServer;

import java.util.Collection;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import org.jspecify.annotations.Nullable;

/** Titles and sounds for everyone or for some players. */
public final class Announcements {
	private static final int FADE = 10;
	private static final int STAY = 70;

	private Announcements() {
	}

	/** In chat to everyone, with a sound. */
	public static void send(OmenServer omen, Component text, SoundEvent sound, float volume) {
		omen.server.getPlayerList().broadcastSystemMessage(text, false);
		omen.server.getPlayerList().getPlayers().forEach(player -> play(player, sound, volume, 1));
	}

	/** Large, in the middle of the screen of everyone. */
	public static void title(OmenServer omen, Component title, Component under, SoundEvent sound, float pitch) {
		title(omen.server.getPlayerList().getPlayers(), title, under, FADE, STAY, sound, pitch);
	}

	/**
	 * @param fade ticks for coming in, and again for going away
	 * @param stay ticks in between
	 */
	public static void title(Collection<ServerPlayer> players, Component title, Component under, int fade, int stay, @Nullable SoundEvent sound, float pitch) {
		for (ServerPlayer player : players) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(fade, stay, fade));
			player.connection.send(new ClientboundSetSubtitleTextPacket(under));
			player.connection.send(new ClientboundSetTitleTextPacket(title));

			if (sound != null) {
				play(player, sound, 1, pitch);
			}
		}
	}

	/** Only for this player, wherever they are. */
	public static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		play(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), volume, pitch);
	}

	public static void play(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
		player.connection.send(new ClientboundSoundEntityPacket(sound, SoundSource.MASTER, player, volume, pitch, player.getRandom().nextLong()));
	}
}
