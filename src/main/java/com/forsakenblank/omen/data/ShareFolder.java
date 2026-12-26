package com.forsakenblank.omen.data;

import com.forsakenblank.omen.Omen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import io.netty.buffer.ByteBuf;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

/**
 * Folders in {@code config/omen} with what was exported, so it does not belong to one world. Commands use them on the server, and
 * the UI uses them on the player's own game. In singleplayer those are the same.
 */
public enum ShareFolder {
	PRESETS("presets"),
	/** NUL-17: moves that bots learned. */
	MOVES("moves");

	public static final StreamCodec<ByteBuf, ShareFolder> CODEC = ByteBufCodecs.idMapper(ByIdMap.continuous(ShareFolder::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), ShareFolder::ordinal);
	/** The longest text that can be imported, in characters. */
	public static final int MAX_TEXT = 1 << 18;
	private static final String EXTENSION = ".json";

	private final String id;

	ShareFolder(String id) {
		this.id = id;
	}

	public Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(Omen.MOD_ID).resolve(this.id);
	}

	/** The files that can be imported, without {@code .json}. */
	public List<String> list() throws IOException {
		if (!Files.isDirectory(this.path())) {
			return List.of();
		}

		try (Stream<Path> files = Files.list(this.path())) {
			return files.map(file -> file.getFileName().toString())
				.filter(file -> file.endsWith(EXTENSION))
				.map(file -> file.substring(0, file.length() - EXTENSION.length()))
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.toList();
		}
	}

	/** Only reads files that are in the list, so a name can never lead out of the folder. */
	public String read(String name) throws IOException {
		if (!this.list().contains(name)) {
			throw new NoSuchFileException(name + EXTENSION);
		}

		Path file = this.path().resolve(name + EXTENSION);

		if (Files.size(file) > MAX_TEXT) {
			throw new IOException(name + EXTENSION + " is too large");
		}

		return Files.readString(file);
	}

	/** Saves what was exported and gives the name of its file. Never replaces a file that is different. */
	public String write(String id, String text) throws IOException {
		String name = id;
		int number = 1;

		while (Files.exists(this.path().resolve(name + EXTENSION)) && !Files.readString(this.path().resolve(name + EXTENSION)).equals(text)) {
			number++;
			name = id + "_" + number;
		}

		JsonFile.write(this.path().resolve(name + EXTENSION), text);
		return name + EXTENSION;
	}
}
