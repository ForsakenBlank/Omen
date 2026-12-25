package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.List;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Who gets an outline in the game of someone with X-Sense. Empty when it is off.
 *
 * @param marks  players that the game knows about
 * @param hidden players that it does not know about, which are only sent when a setting allows it
 */
public record XSensePayload(List<Mark> marks, List<Hidden> hidden) implements CustomPacketPayload {
	public static final XSensePayload NOTHING = new XSensePayload(List.of(), List.of());
	public static final Type<XSensePayload> TYPE = new Type<>(Omen.id("x_sense"));
	public static final StreamCodec<ByteBuf, XSensePayload> CODEC = StreamCodec.composite(
		Mark.CODEC.apply(ByteBufCodecs.list()), XSensePayload::marks,
		Hidden.CODEC.apply(ByteBufCodecs.list()), XSensePayload::hidden,
		XSensePayload::new);

	@Override
	public Type<XSensePayload> type() {
		return TYPE;
	}

	/** @param colour as 0xRRGGBB */
	public record Mark(int entityId, int colour) {
		static final StreamCodec<ByteBuf, Mark> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Mark::entityId,
			ByteBufCodecs.INT, Mark::colour,
			Mark::new);
	}

	/**
	 * @param number only for telling them apart, and not the ID of the entity
	 * @param place  where their feet are
	 */
	public record Hidden(int number, Vec3 place, float width, float height, int colour) {
		static final StreamCodec<ByteBuf, Hidden> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Hidden::number,
			Vec3.STREAM_CODEC, Hidden::place,
			ByteBufCodecs.FLOAT, Hidden::width,
			ByteBufCodecs.FLOAT, Hidden::height,
			ByteBufCodecs.INT, Hidden::colour,
			Hidden::new);
	}
}
