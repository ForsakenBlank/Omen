package com.forsakenblank.omen.log;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.data.IoThread;
import com.forsakenblank.omen.moderation.ModerationSettings;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Who changed which block and took what, in one file per day and region of 512 by 512 blocks. The server thread only
 * collects entries. Turning them into text, writing, searching and deleting all happen on a thread of its own, so that a
 * long search does not hold up the other files of Omen either.
 */
public final class BlockLog {
	private static final String EXTENSION = ".jsonl";
	private static final int REGION_BITS = 9;
	private static final int FLUSH_EVERY = 20;
	private static final int CLEAN_EVERY = 20 * 60 * 60 * 6;
	private static final int MOST_WAITING = 2000;
	/** Looking for regions one by one only makes sense for this many. */
	private static final int MOST_REGIONS = 64;

	private final OmenServer omen;
	private final Path folder;
	private final IoThread thread = new IoThread("Omen block log");
	private final DynamicOps<JsonElement> ops;
	private List<Waiting> waiting = new ArrayList<>();

	private record Waiting(ResourceKey<Level> world, BlockEntry entry) {
	}

	/** Gets entries one by one, newest first. */
	@FunctionalInterface
	public interface Reader {
		/** Gives false when it does not need any older ones. */
		boolean next(BlockEntry entry);
	}

	public BlockLog(OmenServer omen) {
		this.omen = omen;
		this.folder = omen.folder.resolve("logs").resolve("blocks");
		this.ops = omen.server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		omen.scheduler.every(FLUSH_EVERY, this::flush);
		omen.scheduler.every(CLEAN_EVERY, this::clean);
		omen.scheduler.after(FLUSH_EVERY, this::clean);
	}

	// Writing

	public void add(ResourceKey<Level> world, BlockEntry entry) {
		this.waiting.add(new Waiting(world, entry));

		if (this.waiting.size() >= MOST_WAITING) {
			this.flush();
		}
	}

	/** Hands over everything that was collected. */
	public void flush() {
		if (this.waiting.isEmpty()) {
			return;
		}

		List<Waiting> writing = this.waiting;
		this.waiting = new ArrayList<>();
		this.thread.run("write the block log", () -> this.write(writing));
	}

	private void write(List<Waiting> entries) throws IOException {
		Map<Path, StringBuilder> files = new LinkedHashMap<>();

		for (Waiting waiting : entries) {
			BlockEntry entry = waiting.entry;

			try {
				String line = entry.write(this.ops);
				files.computeIfAbsent(this.file(waiting.world, entry), file -> new StringBuilder()).append(line).append('\n');
			} catch (RuntimeException e) {
				Omen.LOGGER.error("Could not log a change at {}", entry.pos().toShortString(), e);
			}
		}

		for (Map.Entry<Path, StringBuilder> file : files.entrySet()) {
			MonthlyLog.append(file.getKey(), file.getValue().toString());
		}
	}

	private Path worldFolder(ResourceKey<Level> world) {
		return this.folder.resolve(world.identifier().toDebugFileName());
	}

	private Path file(ResourceKey<Level> world, BlockEntry entry) {
		return this.worldFolder(world)
			.resolve((entry.pos().getX() >> REGION_BITS) + "." + (entry.pos().getZ() >> REGION_BITS))
			.resolve(day(entry.time()) + EXTENSION);
	}

	private static LocalDate day(long time) {
		return LocalDate.ofInstant(Instant.ofEpochMilli(time), ZoneOffset.UTC);
	}

	// Searching

	/** Shows everything in an area to the reader, on the thread of this log. */
	public <T> CompletableFuture<T> read(LogArea area, Reader reader, Supplier<T> result) {
		this.omen.blocks.flush();
		this.flush();
		return this.thread.supply(() -> {
			this.scan(area, reader);
			return result.get();
		});
	}

	public CompletableFuture<List<BlockEntry>> page(LogArea area, Predicate<BlockEntry> filter, int skip, int limit) {
		List<BlockEntry> found = new ArrayList<>();
		int[] toSkip = {skip};
		return this.read(area, entry -> {
			if (filter.test(entry) && toSkip[0]-- <= 0) {
				found.add(entry);
			}

			return found.size() < limit;
		}, () -> found);
	}

	private void scan(LogArea area, Reader reader) throws IOException {
		// All regions of one day together, because they have to be in order.
		Map<LocalDate, List<Path>> days = new TreeMap<>(Comparator.reverseOrder());
		LocalDate oldest = day(Math.max(0, area.since()));

		for (Path region : this.regions(area)) {
			for (Path file : list(region)) {
				LocalDate day = dayOf(file);

				if (day != null && !day.isBefore(oldest)) {
					days.computeIfAbsent(day, any -> new ArrayList<>()).add(file);
				}
			}
		}

		for (List<Path> files : days.values()) {
			List<BlockEntry> entries = new ArrayList<>();

			for (Path file : files) {
				// Not with Files.lines, which gives up at half a letter that a crash left behind.
				try (BufferedReader lines = new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
					lines.lines().forEach(line -> {
						BlockPos place = BlockEntry.placeOf(line);
						BlockEntry entry = place == null || !area.contains(place) ? null : BlockEntry.read(line, this.ops);

						if (entry != null && entry.time() >= area.since()) {
							entries.add(entry);
						}
					});
				}
			}

			// Entries of the same moment stay in the order in which they were written.
			entries.sort(Comparator.comparingLong(BlockEntry::time));

			for (int i = entries.size() - 1; i >= 0; i--) {
				if (!reader.next(entries.get(i))) {
					return;
				}
			}
		}
	}

	private List<Path> regions(LogArea area) throws IOException {
		Path world = this.worldFolder(area.world());
		int fromX = area.box().minX() >> REGION_BITS;
		int toX = area.box().maxX() >> REGION_BITS;
		int fromZ = area.box().minZ() >> REGION_BITS;
		int toZ = area.box().maxZ() >> REGION_BITS;

		if ((long) (toX - fromX + 1) * (toZ - fromZ + 1) > MOST_REGIONS) {
			return list(world);
		}

		List<Path> regions = new ArrayList<>();

		for (int x = fromX; x <= toX; x++) {
			for (int z = fromZ; z <= toZ; z++) {
				regions.add(world.resolve(x + "." + z));
			}
		}

		return regions;
	}

	private static List<Path> list(Path folder) throws IOException {
		if (!Files.isDirectory(folder)) {
			return List.of();
		}

		try (Stream<Path> files = Files.list(folder)) {
			return files.toList();
		}
	}

	private static LocalDate dayOf(Path file) {
		String name = file.getFileName().toString();

		try {
			return name.endsWith(EXTENSION) ? LocalDate.parse(name.substring(0, name.length() - EXTENSION.length())) : null;
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	// Deleting

	/** Deletes the files of days that are too long ago. */
	public void clean() {
		LocalDate oldest = LocalDate.now(ZoneOffset.UTC).minusDays(this.omen.settings.get(ModerationSettings.LOG_DAYS));
		this.thread.run("delete old block logs", () -> {
			for (Path world : list(this.folder)) {
				for (Path region : list(world)) {
					List<Path> files = list(region);
					int left = files.size();

					for (Path file : files) {
						LocalDate day = dayOf(file);

						if (day != null && day.isBefore(oldest)) {
							Files.delete(file);
							left--;
						}
					}

					if (left == 0 && Files.isDirectory(region)) {
						Files.delete(region);
					}
				}
			}
		});
	}

	/** Writes everything, then stops. */
	public void close() {
		this.flush();
		this.thread.close();
	}
}
