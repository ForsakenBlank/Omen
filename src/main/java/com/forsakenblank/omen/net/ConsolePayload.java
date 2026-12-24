package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Marks the start and the end of the messages that answer a command from the Omen console. */
public record ConsolePayload(boolean start) implements CustomPacketPayload {
	public static final Type<ConsolePayload> TYPE = new Type<>(Omen.id("console"));
	public static final StreamCodec<ByteBuf, ConsolePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, ConsolePayload::start,
		ConsolePayload::new);

	@Override
	public Type<ConsolePayload> type() {
		return TYPE;
	}
}
