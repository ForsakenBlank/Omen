package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player runs a command from the Omen console, without a slash. They need the same access as when typing it in chat. */
public record RunPayload(String command) implements CustomPacketPayload {
	/** Long enough for a setting that is a long list of items. */
	public static final int MAX_LENGTH = 8192;

	public static final Type<RunPayload> TYPE = new Type<>(Omen.id("run"));
	public static final StreamCodec<ByteBuf, RunPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(MAX_LENGTH), RunPayload::command,
		RunPayload::new);

	@Override
	public Type<RunPayload> type() {
		return TYPE;
	}
}
