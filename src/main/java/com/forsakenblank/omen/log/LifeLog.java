package com.forsakenblank.omen.log;

import com.forsakenblank.omen.core.OmenServer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

/** Records every life and max heart that is gained or lost. Only added to, so an undo is a new entry. */
public final class LifeLog {
	private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz0123456789";
	private static final int ID_LENGTH = 6;

	/** @param undone if a newer entry took it back */
	public record Line(LifeEntry entry, boolean undone) {
	}

	private final OmenServer omen;
	private final MonthlyLog log;
	private long recorded;

	public LifeLog(OmenServer omen) {
		this.omen = omen;
		this.log = new MonthlyLog(omen.folder.resolve("logs").resolve("lives"), omen.io);
	}

	/** How many entries were added since the server started. */
	public long recorded() {
		return this.recorded;
	}

	public LifeEntry record(boolean hearts, LifeEntry.Kind kind, int amount, LifeEntry.Person target, LifeEntry.Person cause, String undoes) {
		StringBuilder id = new StringBuilder();

		for (int i = 0; i < ID_LENGTH; i++) {
			id.append(LETTERS.charAt(ThreadLocalRandom.current().nextInt(LETTERS.length())));
		}

		LifeEntry entry = new LifeEntry(id.toString(), Instant.now().truncatedTo(ChronoUnit.SECONDS), hearts, kind, amount, target, cause, undoes);
		this.log.add(entry.write());
		this.recorded++;
		this.omen.views.changed();
		return entry;
	}

	/** Reads newest first. Only entries the filter lets through. */
	public CompletableFuture<List<Line>> read(Predicate<LifeEntry> filter, int skip, int limit) {
		// The entry that takes something back is always newer, so it was seen before what it takes back.
		Set<String> undone = new HashSet<>();
		return this.log.read(json -> {
			LifeEntry entry = LifeEntry.read(json);

			if (entry == null) {
				return false;
			}

			if (!entry.undoes().isEmpty()) {
				undone.add(entry.undoes());
			}

			return filter.test(entry);
		}, skip, limit).thenApply(entries -> entries.stream()
			.map(LifeEntry::read)
			.map(entry -> new Line(entry, undone.contains(entry.id())))
			.toList());
	}

	/** The entry with this ID, or null. */
	public CompletableFuture<@Nullable Line> find(String id) {
		return this.read(entry -> entry.id().equals(id), 0, 1).thenApply(lines -> lines.isEmpty() ? null : lines.getFirst());
	}
}
