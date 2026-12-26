package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player clicked while they are inside of a mob.
 *
 * @param power  true for a right click, which is what the mob is known for, and false for its attack
 * @param yaw    where the player looks
 * @param target the entity ID of who they look at, or {@link #NOBODY}
 */
public record PossessActPayload(boolean power, float yaw, float pitch, int target) implements CustomPacketPayload {
	public static final int NOBODY = -1;
	public static final Type<PossessActPayload> TYPE = new Type<>(Omen.id("possess_act"));
	public static final StreamCodec<ByteBuf, PossessActPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, PossessActPayload::power,
		ByteBufCodecs.FLOAT, PossessActPayload::yaw,
		ByteBufCodecs.FLOAT, PossessActPayload::pitch,
		ByteBufCodecs.VAR_INT, PossessActPayload::target,
		PossessActPayload::new);

	@Override
	public Type<PossessActPayload> type() {
		return TYPE;
	}

	/** If these are numbers that something can be done with. */
	public boolean isPossible() {
		return Float.isFinite(this.yaw) && Float.isFinite(this.pitch);
	}
}
