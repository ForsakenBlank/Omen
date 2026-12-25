package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.setting.SettingType;

import java.util.HashMap;
import java.util.Map;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Lets an admin see the Omen screen as someone else would. Nothing can be changed from it.
 *
 * @param name  who it is, or which role
 * @param pages the values of server settings pages that both may see, by page and setting key
 */
public record PreviewPayload(Component name, AccessPayload access, Map<String, Map<String, String>> pages) implements CustomPacketPayload {
	public static final Type<PreviewPayload> TYPE = new Type<>(Omen.id("preview"));
	private static final StreamCodec<ByteBuf, Map<String, String>> VALUES = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(SettingType.MAX_TEXT));
	public static final StreamCodec<RegistryFriendlyByteBuf, PreviewPayload> CODEC = StreamCodec.composite(
		ComponentSerialization.TRUSTED_STREAM_CODEC, PreviewPayload::name,
		AccessPayload.CODEC, PreviewPayload::access,
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, VALUES), PreviewPayload::pages,
		PreviewPayload::new);

	@Override
	public Type<PreviewPayload> type() {
		return TYPE;
	}
}
