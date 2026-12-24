package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells a player's game to let go of a wall and to sink into water, because the server does not allow it now. */
public record LetGoPayload() implements CustomPacketPayload {
	public static final LetGoPayload INSTANCE = new LetGoPayload();
	public static final Type<LetGoPayload> TYPE = new Type<>(Omen.id("let_go"));
	public static final StreamCodec<ByteBuf, LetGoPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<LetGoPayload> type() {
		return TYPE;
	}
}
