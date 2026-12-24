package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.data.JsonFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Presets that were exported. They are in {@code config/omen/presets}, so they do not belong to one world. Commands use
 * this folder on the server, and the UI uses it on the player's own game. In singleplayer that is the same folder.
 */
public final class PresetFiles {
	private static final String EXTENSION = ".json";

	private PresetFiles() {
	}

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve(Omen.MOD_ID).resolve("presets");
	}

	/** The files that can be imported, without {@code .json}. */
	public static List<String> list() throws IOException {
		if (!Files.isDirectory(folder())) {
			return List.of();
		}

		try (Stream<Path> files = Files.list(folder())) {
			return files.map(file -> file.getFileName().toString())
				.filter(file -> file.endsWith(EXTENSION))
				.map(file -> file.substring(0, file.length() - EXTENSION.length()))
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.toList();
		}
	}

	/** Only reads files that are in the list, so a name can never lead out of the folder. */
	public static String read(String name) throws IOException {
		if (!list().contains(name)) {
			throw new NoSuchFileException(name + EXTENSION);
		}

		Path file = folder().resolve(name + EXTENSION);

		if (Files.size(file) > PresetStore.MAX_TEXT) {
			throw new IOException(name + EXTENSION + " is too large");
		}

		return Files.readString(file);
	}

	/** Saves an exported preset and gives the name of its file. Never replaces a file that is different. */
	public static String write(String id, String text) throws IOException {
		String name = id;
		int number = 1;

		while (Files.exists(folder().resolve(name + EXTENSION)) && !Files.readString(folder().resolve(name + EXTENSION)).equals(text)) {
			number++;
			name = id + "_" + number;
		}

		JsonFile.write(folder().resolve(name + EXTENSION), text);
		return name + EXTENSION;
	}
}
