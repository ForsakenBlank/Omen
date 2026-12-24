package com.forsakenblank.omen.data;

import com.forsakenblank.omen.Omen;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;

import org.jspecify.annotations.Nullable;

/**
 * Compressed files with a version number, for items. Reading and writing belong on an {@link IoThread}. A file that cannot
 * be read is kept as {@code .broken}, and is never overwritten.
 */
public final class NbtFile {
	private static final String VERSION = "OmenVersion";
	private static final int NEWEST = 1;

	private NbtFile() {
	}

	/**
	 * @param content null when there is no usable file
	 * @param broken  the new name of a file that could not be read, or null
	 */
	public record Result(@Nullable CompoundTag content, @Nullable String broken) {
	}

	/** Gives an exception when nothing is known about the file, for example because the disk does not answer. */
	public static Result read(Path path) throws IOException {
		if (!Files.exists(path)) {
			return new Result(null, null);
		}

		// Separate from the rest, because a disk that does not answer says nothing about the file.
		byte[] bytes = Files.readAllBytes(path);

		try {
			CompoundTag content = NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap());
			int version = content.getIntOr(VERSION, 0);

			if (version < 1 || version > NEWEST) {
				throw new IOException("Version " + version + " is not known by this version of Omen");
			}

			return new Result(content, null);
		} catch (IOException | RuntimeException e) {
			Omen.LOGGER.error("Could not read {}", path, e);
			return new Result(null, SafeFiles.keepBroken(path).getFileName().toString());
		}
	}

	/** The content must not be changed by anyone else anymore. */
	public static void write(Path path, CompoundTag content) throws IOException {
		content.putInt(VERSION, NEWEST);
		// For updating the items in it when Minecraft changes how they are saved.
		NbtUtils.addCurrentDataVersion(content);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		NbtIo.writeCompressed(content, bytes);
		SafeFiles.write(path, bytes.toByteArray());
	}
}
