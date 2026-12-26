package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * The server put the mob that a player is inside of somewhere else, or did not allow how it moved.
 *
 * @param number counts up. The player's game gives it back in {@link PossessMovePayload}, so that the server can ignore what
 *               was sent before this arrived.
 */
public record PossessPlacePayload(int number, Vec3 place) implements CustomPacketPayload {
	public static final Type<PossessPlacePayload> TYPE = new Type<>(Omen.id("possess_place"));
	public static final StreamCodec<ByteBuf, PossessPlacePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PossessPlacePayload::number,
		Vec3.STREAM_CODEC, PossessPlacePayload::place,
		PossessPlacePayload::new);

	@Override
	public Type<PossessPlacePayload> type() {
		return TYPE;
	}
}
