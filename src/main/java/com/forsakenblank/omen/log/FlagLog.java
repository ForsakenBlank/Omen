package com.forsakenblank.omen.log;

import com.forsakenblank.omen.core.OmenServer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Everything that the cheat flags found. */
public final class FlagLog {
	private final OmenServer omen;
	private final MonthlyLog log;
	private long recorded;

	public FlagLog(OmenServer omen) {
		this.omen = omen;
		this.log = new MonthlyLog(omen.folder.resolve("logs").resolve("flags"), omen.io);
	}

	/** How many entries were added since the server started. */
	public long recorded() {
		return this.recorded;
	}

	public void record(FlagEntry entry) {
		this.log.add(entry.write());
		this.recorded++;
		this.omen.views.changed();
	}

	/**
	 * Reads newest first.
	 *
	 * @param player  a name or UUID, or empty for everyone
	 * @param reveals if the reader may know who was hidden. Otherwise searching for them must not find those entries
	 */
	public CompletableFuture<List<FlagEntry>> read(String player, boolean reveals, int skip, int limit) {
		return this.log.read(json -> {
			FlagEntry entry = FlagEntry.read(json);
			return entry != null && (player.isEmpty()
				|| (entry.who().uuid().equalsIgnoreCase(player) || entry.who().name().equalsIgnoreCase(player)) && (reveals || !entry.who().hidden()));
		}, skip, limit).thenApply(entries -> entries.stream().map(FlagEntry::read).toList());
	}
}
