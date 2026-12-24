package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells a player what they have on and what is on cooldown.
 *
 * @param held     if the panic button is held
 * @param traits   the level of each trait that is on
 * @param lastMove the last {@link MovePayload} that is counted in this
 */
public record ActivityPayload(boolean held, List<Active> active, Map<String, Integer> traits, List<Limit> limits, int lastMove) implements CustomPacketPayload {
	public static final Type<ActivityPayload> TYPE = new Type<>(Omen.id("activity"));
	public static final StreamCodec<ByteBuf, ActivityPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, ActivityPayload::held,
		Active.CODEC.apply(ByteBufCodecs.list()), ActivityPayload::active,
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), ActivityPayload::traits,
		Limit.CODEC.apply(ByteBufCodecs.list()), ActivityPayload::limits,
		ByteBufCodecs.VAR_INT, ActivityPayload::lastMove,
		ActivityPayload::new);

	@Override
	public Type<ActivityPayload> type() {
		return TYPE;
	}

	/** @param ticksLeft -1 without a time limit */
	public record Active(String feature, int level, long ticksLeft) {
		static final StreamCodec<ByteBuf, Active> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Active::feature,
			ByteBufCodecs.VAR_INT, Active::level,
			ByteBufCodecs.VAR_LONG, Active::ticksLeft,
			Active::new);
	}

	/** Times are what is left in milliseconds, because the clocks of two computers differ. {@code maxCharges} is 0 without charges. */
	public record Limit(String feature, long cooldownLeft, int chargesLeft, int maxCharges, long nextCharge) {
		static final StreamCodec<ByteBuf, Limit> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Limit::feature,
			ByteBufCodecs.VAR_LONG, Limit::cooldownLeft,
			ByteBufCodecs.VAR_INT, Limit::chargesLeft,
			ByteBufCodecs.VAR_INT, Limit::maxCharges,
			ByteBufCodecs.VAR_LONG, Limit::nextCharge,
			Limit::new);
	}
}
