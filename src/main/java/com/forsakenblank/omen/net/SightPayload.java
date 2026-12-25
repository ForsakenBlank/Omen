package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.weapon.Zone;

import java.util.List;
import java.util.Optional;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What a player sees of their own super weapons.
 *
 * @param held  the weapon in their hand, or empty
 * @param marks where shots of theirs come down right now
 */
public record SightPayload(Optional<Held> held, List<Zone> marks) implements CustomPacketPayload {
	public static final Type<SightPayload> TYPE = new Type<>(Omen.id("sight"));
	public static final StreamCodec<ByteBuf, SightPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.optional(Held.CODEC), SightPayload::held,
		Zone.CODEC.apply(ByteBufCodecs.list()), SightPayload::marks,
		SightPayload::new);
	public static final SightPayload NOTHING = new SightPayload(Optional.empty(), List.of());

	@Override
	public Type<SightPayload> type() {
		return TYPE;
	}

	public boolean isEmpty() {
		return this.held.isEmpty() && this.marks.isEmpty();
	}

	/** @param range how many blocks away it can be aimed */
	public record Held(int range, Zone.Size size) {
		static final StreamCodec<ByteBuf, Held> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Held::range,
			Zone.Size.CODEC, Held::size,
			Held::new);
	}
}
