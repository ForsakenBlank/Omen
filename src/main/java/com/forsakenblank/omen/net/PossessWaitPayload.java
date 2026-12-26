package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What the mob that a player is inside of has to wait for. In ticks, and 0 when it is ready.
 *
 * @param attack until it can hit again
 * @param power  until what it is known for works again
 */
public record PossessWaitPayload(int attack, int power) implements CustomPacketPayload {
	public static final Type<PossessWaitPayload> TYPE = new Type<>(Omen.id("possess_wait"));
	public static final StreamCodec<ByteBuf, PossessWaitPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PossessWaitPayload::attack,
		ByteBufCodecs.VAR_INT, PossessWaitPayload::power,
		PossessWaitPayload::new);

	@Override
	public Type<PossessWaitPayload> type() {
		return TYPE;
	}
}
