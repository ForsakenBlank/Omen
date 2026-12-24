package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player wants a preset as a file on their own game. The answer is a {@link PresetFilePayload}. */
public record ExportPayload(String preset) implements CustomPacketPayload {
	private static final int MAX_ID_LENGTH = 64;

	public static final Type<ExportPayload> TYPE = new Type<>(Omen.id("export"));
	public static final StreamCodec<ByteBuf, ExportPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), ExportPayload::preset,
		ExportPayload::new);

	@Override
	public Type<ExportPayload> type() {
		return TYPE;
	}
}
