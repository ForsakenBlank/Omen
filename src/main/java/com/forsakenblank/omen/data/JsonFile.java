package com.forsakenblank.omen.data;

import com.forsakenblank.omen.Omen;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.function.UnaryOperator;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jspecify.annotations.Nullable;

/**
 * A JSON file with a version number. A file that cannot be read is kept as {@code .broken} and reported, and is never
 * overwritten.
 */
public final class JsonFile {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String VERSION = "version";

	private final Path path;
	private final List<UnaryOperator<JsonObject>> upgrades;
	private final IoThread io;
	private final Problems problems;
	private boolean locked;

	/**
	 * @param upgrades one step per old version. The first turns version 1 into version 2, so the newest version is the
	 *                 number of steps plus one.
	 */
	public JsonFile(Path path, List<UnaryOperator<JsonObject>> upgrades, IoThread io, Problems problems) {
		this.path = path;
		this.upgrades = upgrades;
		this.io = io;
		this.problems = problems;
	}

	/** Gives null when there is no usable file. */
	public @Nullable JsonObject load() {
		if (!Files.exists(this.path)) {
			return null;
		}

		try {
			return read(Files.readString(this.path), this.upgrades);
		} catch (IOException | RuntimeException e) {
			Omen.LOGGER.error("Could not read {}", this.path, e);
			this.keepBroken();
			return null;
		}
	}

	/** Reads the text of a file and brings it to the newest version. Text that is something else gives any exception. */
	public static JsonObject read(String text, List<UnaryOperator<JsonObject>> upgrades) throws IOException {
		JsonObject json = JsonParser.parseString(text).getAsJsonObject();
		int version = json.get(VERSION).getAsInt();
		int newest = upgrades.size() + 1;

		if (version < 1 || version > newest) {
			throw new IOException("Version " + version + " is not known by this version of Omen");
		}

		for (int step = version; step < newest; step++) {
			json = upgrades.get(step - 1).apply(json);
		}

		return json;
	}

	/** The text of a file with this in it. {@link #read} reads it again. */
	public static String text(JsonObject content, List<UnaryOperator<JsonObject>> upgrades) {
		JsonObject json = new JsonObject();
		json.addProperty(VERSION, upgrades.size() + 1);
		content.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
		return GSON.toJson(json);
	}

	/** Also used when the JSON is fine but what is in it is not. */
	public void keepBroken() {
		Path broken = this.path.resolveSibling(this.path.getFileName() + ".broken");

		if (Files.exists(broken)) {
			broken = this.path.resolveSibling(this.path.getFileName() + "." + System.currentTimeMillis() + ".broken");
		}

		try {
			Files.move(this.path, broken);
			this.problems.report("Could not read " + this.path.getFileName() + ". It was kept as " + broken.getFileName() + " and defaults are used instead.");
		} catch (IOException e) {
			this.locked = true;
			Omen.LOGGER.error("Could not rename {}", this.path, e);
			this.problems.report("Could not read or rename " + this.path.getFileName() + ". Changes to it are not saved until this is fixed and the server restarts.");
		}
	}

	/** Writes on the IO thread. The given JSON must not be changed afterwards. */
	public void save(JsonObject content) {
		if (this.locked) {
			return;
		}

		this.io.run("save " + this.path, () -> write(this.path, text(content, this.upgrades)));
	}

	/** Removes the file, after everything that is still being written. */
	public void delete() {
		this.io.run("delete " + this.path, () -> Files.deleteIfExists(this.path));
	}

	/** Writes to another file first, so that a crash never leaves half a file. */
	public static void write(Path path, String text) throws IOException {
		Files.createDirectories(path.getParent());
		Path temporary = path.resolveSibling(path.getFileName() + ".tmp");

		try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
			ByteBuffer bytes = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));

			while (bytes.hasRemaining()) {
				channel.write(bytes);
			}

			channel.force(true);
		}

		try {
			Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
