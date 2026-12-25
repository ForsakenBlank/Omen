package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Asks the player if they really want to give a life away.
 *
 * @param name who it goes to, the way the player typed it
 */
public record GiftPayload(String name) implements CustomPacketPayload {
	public static final Type<GiftPayload> TYPE = new Type<>(Omen.id("gift"));
	public static final StreamCodec<ByteBuf, GiftPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, GiftPayload::name,
		GiftPayload::new);

	@Override
	public Type<GiftPayload> type() {
		return TYPE;
	}
}
