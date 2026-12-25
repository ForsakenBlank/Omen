package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * An admin looked up a block in inspect mode. Their game opens the history of it.
 *
 * @param title what is there now
 * @param query what to ask the server for, see {@code LogQuery}
 */
public record InspectPayload(Component title, String query) implements CustomPacketPayload {
	public static final Type<InspectPayload> TYPE = new Type<>(Omen.id("inspect"));
	public static final StreamCodec<RegistryFriendlyByteBuf, InspectPayload> CODEC = StreamCodec.composite(
		ComponentSerialization.TRUSTED_STREAM_CODEC, InspectPayload::title,
		ByteBufCodecs.STRING_UTF8, InspectPayload::query,
		InspectPayload::new);

	@Override
	public Type<InspectPayload> type() {
		return TYPE;
	}
}
