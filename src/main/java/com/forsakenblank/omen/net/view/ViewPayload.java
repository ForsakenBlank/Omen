package com.forsakenblank.omen.net.view;

import com.forsakenblank.omen.Omen;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The answer to a {@link WatchPayload}. */
public record ViewPayload(int request, View view) implements CustomPacketPayload {
	public static final int MAX_SIZE = 1 << 23;

	public static final Type<ViewPayload> TYPE = new Type<>(Omen.id("view"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ViewPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ViewPayload::request,
		View.CODEC, ViewPayload::view,
		ViewPayload::new);

	@Override
	public Type<ViewPayload> type() {
		return TYPE;
	}
}
