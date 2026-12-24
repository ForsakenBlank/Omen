package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sent both ways while a player is joining, to tell each other the Omen version. */
public record HelloPayload(String version, int protocol) implements CustomPacketPayload {
	private static final int MAX_VERSION_LENGTH = 64;

	public static final Type<HelloPayload> TYPE = new Type<>(Omen.id("hello"));
	public static final StreamCodec<ByteBuf, HelloPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(MAX_VERSION_LENGTH), HelloPayload::version,
		ByteBufCodecs.VAR_INT, HelloPayload::protocol,
		HelloPayload::new);

	/** What this copy of Omen says about itself. */
	public static HelloPayload own() {
		return new HelloPayload(Omen.version(), Handshake.PROTOCOL);
	}

	@Override
	public Type<HelloPayload> type() {
		return TYPE;
	}
}
