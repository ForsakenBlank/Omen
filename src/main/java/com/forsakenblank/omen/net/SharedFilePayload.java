package com.forsakenblank.omen.net;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.data.ShareFolder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The text of a file with a preset or a move. To the player it is an export, and to the server it is a file to import.
 *
 * @param folder what it is
 * @param id     what to call the file. Not used for an import, because the name is in the text
 */
public record SharedFilePayload(ShareFolder folder, String id, String text) implements CustomPacketPayload {
	private static final int MAX_ID_LENGTH = 64;
	/** A character takes at most three bytes. */
	static final int MAX_SIZE = ShareFolder.MAX_TEXT * 3 + 1024;

	public static final Type<SharedFilePayload> TYPE = new Type<>(Omen.id("shared_file"));
	public static final StreamCodec<ByteBuf, SharedFilePayload> CODEC = StreamCodec.composite(
		ShareFolder.CODEC, SharedFilePayload::folder,
		ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), SharedFilePayload::id,
		ByteBufCodecs.stringUtf8(ShareFolder.MAX_TEXT), SharedFilePayload::text,
		SharedFilePayload::new);

	@Override
	public Type<SharedFilePayload> type() {
		return TYPE;
	}
}
