package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.setting.PresetStore;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The text of a preset file. To the player it is an export, and to the server it is a file to import.
 *
 * @param id what to call the file. Not used for an import, because the name is in the text
 */
public record PresetFilePayload(String id, String text) implements CustomPacketPayload {
	private static final int MAX_ID_LENGTH = 64;
	/** A character takes at most three bytes. */
	static final int MAX_SIZE = PresetStore.MAX_TEXT * 3 + 1024;

	public static final Type<PresetFilePayload> TYPE = new Type<>(Omen.id("preset_file"));
	public static final StreamCodec<ByteBuf, PresetFilePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), PresetFilePayload::id,
		ByteBufCodecs.stringUtf8(PresetStore.MAX_TEXT), PresetFilePayload::text,
		PresetFilePayload::new);

	@Override
	public Type<PresetFilePayload> type() {
		return TYPE;
	}
}
