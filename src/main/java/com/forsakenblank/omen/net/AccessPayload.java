package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.setting.SettingType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells a player what they may use. Never holds anything they have no access to.
 *
 * @param nodes      the settings pages and admin tools they have, as permission names
 * @param seesHidden if they see cloaked and disguised players as they really are
 * @param roles      their own roles, from the highest priority to the lowest
 */
public record AccessPayload(boolean owner, List<FeatureAccess> features, List<String> nodes, boolean seesHidden, List<OwnRole> roles) implements CustomPacketPayload {
	public static final Type<AccessPayload> TYPE = new Type<>(Omen.id("access"));
	public static final StreamCodec<ByteBuf, AccessPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, AccessPayload::owner,
		FeatureAccess.CODEC.apply(ByteBufCodecs.list()), AccessPayload::features,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), AccessPayload::nodes,
		ByteBufCodecs.BOOL, AccessPayload::seesHidden,
		OwnRole.CODEC.apply(ByteBufCodecs.list()), AccessPayload::roles,
		AccessPayload::new);

	@Override
	public Type<AccessPayload> type() {
		return TYPE;
	}

	/**
	 * @param levels   the allowed levels as bits, bit 0 is level 1
	 * @param settings the values that count for this player, by setting key and written as text
	 */
	public record FeatureAccess(String id, int levels, boolean edit, Map<String, String> settings) {
		static final StreamCodec<ByteBuf, FeatureAccess> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, FeatureAccess::id,
			ByteBufCodecs.VAR_INT, FeatureAccess::levels,
			ByteBufCodecs.BOOL, FeatureAccess::edit,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT)), FeatureAccess::settings,
			FeatureAccess::new);
	}

	/** @param temporary if they only have it for a time */
	public record OwnRole(String name, int colour, boolean temporary) {
		static final StreamCodec<ByteBuf, OwnRole> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, OwnRole::name,
			ByteBufCodecs.INT, OwnRole::colour,
			ByteBufCodecs.BOOL, OwnRole::temporary,
			OwnRole::new);

		public MutableComponent displayName() {
			return Component.literal(this.name).withColor(this.colour);
		}
	}
}
