package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Something on the server pushed the mob that a player is inside of, such as a hit. The speed is added to the one it has. */
public record PossessPushPayload(Vec3 speed) implements CustomPacketPayload {
	public static final Type<PossessPushPayload> TYPE = new Type<>(Omen.id("possess_push"));
	public static final StreamCodec<ByteBuf, PossessPushPayload> CODEC = StreamCodec.composite(
		Vec3.STREAM_CODEC, PossessPushPayload::speed,
		PossessPushPayload::new);

	@Override
	public Type<PossessPushPayload> type() {
		return TYPE;
	}
}
