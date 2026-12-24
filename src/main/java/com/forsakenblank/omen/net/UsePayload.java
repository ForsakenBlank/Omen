package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player asks to use a feature, the same as {@code /omen use}. For keys, because the answers go to chat. Level 0 is the default level. */
public record UsePayload(String feature, int level, String options) implements CustomPacketPayload {
	private static final int MAX_ID_LENGTH = 64;
	private static final int MAX_OPTIONS_LENGTH = 256;

	public static final Type<UsePayload> TYPE = new Type<>(Omen.id("use"));
	public static final StreamCodec<ByteBuf, UsePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), UsePayload::feature,
		ByteBufCodecs.VAR_INT, UsePayload::level,
		ByteBufCodecs.stringUtf8(MAX_OPTIONS_LENGTH), UsePayload::options,
		UsePayload::new);

	@Override
	public Type<UsePayload> type() {
		return TYPE;
	}
}
