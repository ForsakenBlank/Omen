package com.forsakenblank.omen.log;

import com.forsakenblank.omen.core.OmenServer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Every use of a super weapon. */
public final class WeaponLog {
	private final OmenServer omen;
	private final MonthlyLog log;
	private long recorded;

	public WeaponLog(OmenServer omen) {
		this.omen = omen;
		this.log = new MonthlyLog(omen.folder.resolve("logs").resolve("weapons"), omen.io);
	}

	/** How many entries were added since the server started. */
	public long recorded() {
		return this.recorded;
	}

	public void record(WeaponEntry entry) {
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
	public CompletableFuture<List<WeaponEntry>> read(String player, boolean reveals, int skip, int limit) {
		return this.log.read(json -> {
			WeaponEntry entry = WeaponEntry.read(json);
			return entry != null && (player.isEmpty()
				|| (entry.who().uuid().equalsIgnoreCase(player) || entry.who().name().equalsIgnoreCase(player)) && (reveals || !entry.who().hidden()));
		}, skip, limit).thenApply(entries -> entries.stream().map(WeaponEntry::read).toList());
	}
}
