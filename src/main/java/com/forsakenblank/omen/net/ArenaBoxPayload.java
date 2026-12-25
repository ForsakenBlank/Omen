package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.List;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The boxes of lines around arenas in the dimension that a player is in, and around the area they are selecting. */
public record ArenaBoxPayload(List<Box> boxes) implements CustomPacketPayload {
	public static final Type<ArenaBoxPayload> TYPE = new Type<>(Omen.id("arena_boxes"));
	public static final StreamCodec<ByteBuf, ArenaBoxPayload> CODEC = StreamCodec.composite(
		Box.CODEC.apply(ByteBufCodecs.list()), ArenaBoxPayload::boxes,
		ArenaBoxPayload::new);

	@Override
	public Type<ArenaBoxPayload> type() {
		return TYPE;
	}

	/**
	 * @param min    the first block inside of it
	 * @param max    the last block inside of it
	 * @param colour as 0xRRGGBB
	 */
	public record Box(BlockPos min, BlockPos max, int colour) {
		static final StreamCodec<ByteBuf, Box> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Box::min,
			BlockPos.STREAM_CODEC, Box::max,
			ByteBufCodecs.INT, Box::colour,
			Box::new);
	}
}
