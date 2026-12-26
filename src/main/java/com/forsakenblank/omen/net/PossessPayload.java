package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.Optional;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Tells a player's game that it moves a mob from now on, because the player is inside of it. Empty when that is over. Nobody
 * else gets this.
 */
public record PossessPayload(Optional<Inside> inside) implements CustomPacketPayload {
	public static final PossessPayload NOTHING = new PossessPayload(Optional.empty());
	public static final Type<PossessPayload> TYPE = new Type<>(Omen.id("possess"));
	public static final StreamCodec<ByteBuf, PossessPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.optional(Inside.CODEC), PossessPayload::inside,
		PossessPayload::new);

	@Override
	public Type<PossessPayload> type() {
		return TYPE;
	}

	/**
	 * @param mob    the entity ID of the mob
	 * @param number the same as in {@link PossessPlacePayload}
	 * @param place  where the mob is on the server
	 */
	public record Inside(int mob, int number, Vec3 place) {
		private static final StreamCodec<ByteBuf, Inside> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Inside::mob,
			ByteBufCodecs.VAR_INT, Inside::number,
			Vec3.STREAM_CODEC, Inside::place,
			Inside::new);
	}
}
