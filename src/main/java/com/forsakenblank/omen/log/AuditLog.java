package com.forsakenblank.omen.log;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonObject;

import org.jspecify.annotations.Nullable;

/** Records what admins do, including the owner. Nothing in game can edit or clear it. */
public final class AuditLog {
	private static final int MAX_RECENT = 60;

	private final OmenServer omen;
	private final MonthlyLog log;
	/** Newest first. For the admin console, which follows along. */
	private final Deque<AuditEntry> recent = new ArrayDeque<>();
	private long recorded;

	public AuditLog(OmenServer omen) {
		this.omen = omen;
		this.log = new MonthlyLog(omen.folder.resolve("logs").resolve("audit"), omen.io);
		// Reading comes before everything that is written from now on, so nothing is in there twice.
		this.read(null, 0, MAX_RECENT).thenAcceptAsync(older -> older.stream()
			.limit(MAX_RECENT - this.recent.size())
			.forEach(this.recent::addLast), omen.server);
	}

	public List<AuditEntry> recent() {
		return List.copyOf(this.recent);
	}

	/** How many entries were added since the server started. Commands use it to see if they were recorded already. */
	public long recorded() {
		return this.recorded;
	}

	public void record(Actor actor, String action, String target, String before, String after) {
		UUID id = actor.id();
		this.recorded++;
		AuditEntry entry = new AuditEntry(
			Instant.now().truncatedTo(ChronoUnit.SECONDS),
			id == null ? "console" : id.toString(),
			actor.name(),
			action,
			target,
			before,
			after);
		this.log.add(entry.write());
		this.recent.addFirst(entry);

		if (this.recent.size() > MAX_RECENT) {
			this.recent.removeLast();
		}

		// Nothing that admins look at changes without being recorded here.
		this.omen.views.changed();
	}

	/** Reads newest first. With a player name, only what they did and what was done to them. */
	public CompletableFuture<List<AuditEntry>> read(@Nullable String player, int skip, int limit) {
		return this.log
			.read(entry -> player == null || matches(entry, player), skip, limit)
			.thenApply(entries -> entries.stream().map(AuditEntry::read).toList());
	}

	private static boolean matches(JsonObject entry, String player) {
		String target = AuditEntry.text(entry, "target").toLowerCase(Locale.ROOT);
		String name = player.toLowerCase(Locale.ROOT);
		return AuditEntry.text(entry, "actorName").equalsIgnoreCase(player) || target.equals(name) || target.endsWith("player " + name);
	}
}
