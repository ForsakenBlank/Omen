package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/**
 * Where the arrow of Tracker points. Only has the direction, so that the game does not learn more than the level allows.
 *
 * @param text what is under the arrow, such as the name and the distance
 * @param yaw  the direction in the world. Only counts for {@link State#POINTING}
 */
public record TrackerPayload(State state, Component text, float yaw) implements CustomPacketPayload {
	public static final TrackerPayload NOTHING = new TrackerPayload(State.OFF, Component.empty(), 0);
	public static final Type<TrackerPayload> TYPE = new Type<>(Omen.id("tracker"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TrackerPayload> CODEC = StreamCodec.composite(
		State.CODEC, TrackerPayload::state,
		ComponentSerialization.TRUSTED_STREAM_CODEC, TrackerPayload::text,
		ByteBufCodecs.FLOAT, TrackerPayload::yaw,
		TrackerPayload::new);

	@Override
	public Type<TrackerPayload> type() {
		return TYPE;
	}

	public enum State {
		OFF,
		POINTING,
		/** The player stands where the other one was seen last, or the other one is in another dimension. Only the text is shown. */
		NO_DIRECTION;

		private static final StreamCodec<ByteBuf, State> CODEC = ByteBufCodecs.idMapper(
			ByIdMap.continuous(State::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), State::ordinal);
	}
}
