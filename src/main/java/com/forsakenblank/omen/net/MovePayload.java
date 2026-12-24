package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/**
 * A player's game did a movement of Omen, and the server has to check it. Arrives in order with Minecraft's own movement
 * packets.
 *
 * @param id counts up. The server gives the last one back in {@link ActivityPayload}, so that the game knows what is in there.
 */
public record MovePayload(int id, Kind kind) implements CustomPacketPayload {
	public static final Type<MovePayload> TYPE = new Type<>(Omen.id("move"));
	public static final StreamCodec<ByteBuf, MovePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, MovePayload::id,
		Kind.CODEC, MovePayload::kind,
		MovePayload::new);

	@Override
	public Type<MovePayload> type() {
		return TYPE;
	}

	public enum Kind {
		/** Let go of the wall. Also what a number that does not exist turns into, because it does nothing. */
		LET_GO,
		/** One jump in the air. */
		JUMP,
		DASH,
		/** Took hold of a wall. */
		CLIMB,
		/** Stepped onto water or lava. */
		STEP_ON_FLUID;

		private static final StreamCodec<ByteBuf, Kind> CODEC = ByteBufCodecs.idMapper(
			ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal);
	}
}
