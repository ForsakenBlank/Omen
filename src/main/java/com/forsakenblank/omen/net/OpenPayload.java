package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Opens the Omen screen of a player who typed {@code /omen}. */
public record OpenPayload() implements CustomPacketPayload {
	public static final OpenPayload INSTANCE = new OpenPayload();
	public static final Type<OpenPayload> TYPE = new Type<>(Omen.id("open"));
	public static final StreamCodec<ByteBuf, OpenPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<OpenPayload> type() {
		return TYPE;
	}
}
