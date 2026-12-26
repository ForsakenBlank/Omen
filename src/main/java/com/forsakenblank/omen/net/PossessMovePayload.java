package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * A player's game moved the mob that they are inside of, and the server has to check it.
 *
 * @param number the last {@link PossessPlacePayload} that is counted in this
 * @param yaw    where the player looks
 */
public record PossessMovePayload(int number, Vec3 place, float yaw, float pitch, Touch touch) implements CustomPacketPayload {
	public static final Type<PossessMovePayload> TYPE = new Type<>(Omen.id("possess_move"));
	public static final StreamCodec<ByteBuf, PossessMovePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PossessMovePayload::number,
		Vec3.STREAM_CODEC, PossessMovePayload::place,
		ByteBufCodecs.FLOAT, PossessMovePayload::yaw,
		ByteBufCodecs.FLOAT, PossessMovePayload::pitch,
		Touch.CODEC, PossessMovePayload::touch,
		PossessMovePayload::new);

	@Override
	public Type<PossessMovePayload> type() {
		return TYPE;
	}

	/** If these are numbers that something can be done with. */
	public boolean isPossible() {
		return this.place.isFinite() && Float.isFinite(this.yaw) && Float.isFinite(this.pitch);
	}

	/**
	 * What the mob touches, as far as the player's game knows.
	 *
	 * @param ground if it stands on something
	 * @param wall   if it walked into something
	 * @param climbs if it goes up a wall
	 * @param hopped if it jumped by itself since the last one, like slimes and rabbits do to get forward
	 */
	public record Touch(boolean ground, boolean wall, boolean climbs, boolean hopped) {
		private static final StreamCodec<ByteBuf, Touch> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Touch::ground,
			ByteBufCodecs.BOOL, Touch::wall,
			ByteBufCodecs.BOOL, Touch::climbs,
			ByteBufCodecs.BOOL, Touch::hopped,
			Touch::new);
	}
}
