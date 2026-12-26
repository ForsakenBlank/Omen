package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.data.ShareFolder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player wants a preset or a move as a file on their own game. The answer is a {@link SharedFilePayload}.
 *
 * @param folder which of them it is
 */
public record ExportPayload(ShareFolder folder, String id) implements CustomPacketPayload {
	private static final int MAX_ID_LENGTH = 64;

	public static final Type<ExportPayload> TYPE = new Type<>(Omen.id("export"));
	public static final StreamCodec<ByteBuf, ExportPayload> CODEC = StreamCodec.composite(
		ShareFolder.CODEC, ExportPayload::folder,
		ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), ExportPayload::id,
		ExportPayload::new);

	@Override
	public Type<ExportPayload> type() {
		return TYPE;
	}
}
