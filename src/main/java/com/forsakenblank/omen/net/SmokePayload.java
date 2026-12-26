package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.List;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** The clouds of smoke near a player that they cannot see through. Never says who is inside. */
public record SmokePayload(List<Cloud> clouds) implements CustomPacketPayload {
	public static final SmokePayload NOTHING = new SmokePayload(List.of());
	public static final Type<SmokePayload> TYPE = new Type<>(Omen.id("smoke"));
	public static final StreamCodec<ByteBuf, SmokePayload> CODEC = StreamCodec.composite(
		Cloud.CODEC.apply(ByteBufCodecs.list()), SmokePayload::clouds,
		SmokePayload::new);

	@Override
	public Type<SmokePayload> type() {
		return TYPE;
	}

	/** @param sight how many blocks far someone inside can see */
	public record Cloud(Vec3 centre, float radius, float sight) {
		static final StreamCodec<ByteBuf, Cloud> CODEC = StreamCodec.composite(
			Vec3.STREAM_CODEC, Cloud::centre,
			ByteBufCodecs.FLOAT, Cloud::radius,
			ByteBufCodecs.FLOAT, Cloud::sight,
			Cloud::new);
	}
}
