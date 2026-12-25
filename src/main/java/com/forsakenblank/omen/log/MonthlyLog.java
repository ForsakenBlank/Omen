package com.forsakenblank.omen.log;

import com.forsakenblank.omen.data.IoThread;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/** A log with one JSON entry per line and one file per month. It can only be added to. */
public final class MonthlyLog {
	private static final String EXTENSION = ".jsonl";

	private final Path folder;
	private final IoThread io;

	public MonthlyLog(Path folder, IoThread io) {
		this.folder = folder;
		this.io = io;
	}

	public void add(JsonObject entry) {
		String line = entry + "\n";
		Path file = this.folder.resolve(YearMonth.now(ZoneOffset.UTC) + EXTENSION);
		this.io.run("write to " + file, () -> append(file, line));
	}

	/** Adds whole lines to a file, which is made when it is not there yet. */
	static void append(Path file, String line) throws IOException {
		Files.createDirectories(file.getParent());

		try (RandomAccessFile access = new RandomAccessFile(file.toFile(), "rw")) {
			long length = access.length();
			String text = line;

			if (length > 0) {
				access.seek(length - 1);

				// A crash can leave half a line behind. Start on a new one, so that only that line is lost.
				if (access.read() != '\n') {
					text = "\n" + line;
				}
			}

			access.seek(length);
			access.write(text.getBytes(StandardCharsets.UTF_8));
		}
	}

	/** Reads newest first on the IO thread. Asks for one more than fits on a page, to know if there is a next page. */
	public CompletableFuture<List<JsonObject>> read(Predicate<JsonObject> filter, int skip, int limit) {
		return this.io.supply(() -> {
			List<JsonObject> result = new ArrayList<>();
			int toSkip = skip;

			for (Path file : this.files()) {
				List<String> lines = Files.readAllLines(file);

				for (int i = lines.size() - 1; i >= 0; i--) {
					JsonObject entry;

					try {
						entry = JsonParser.parseString(lines.get(i)).getAsJsonObject();
					} catch (JsonParseException | IllegalStateException e) {
						continue;
					}

					if (!filter.test(entry)) {
						continue;
					}

					if (toSkip > 0) {
						toSkip--;
						continue;
					}

					result.add(entry);

					if (result.size() >= limit) {
						return result;
					}
				}
			}

			return result;
		});
	}

	private List<Path> files() throws IOException {
		if (!Files.isDirectory(this.folder)) {
			return List.of();
		}

		try (Stream<Path> files = Files.list(this.folder)) {
			return files
				.filter(file -> file.getFileName().toString().endsWith(EXTENSION))
				.sorted(Comparator.comparing((Path file) -> file.getFileName().toString()).reversed())
				.toList();
		}
	}
}
