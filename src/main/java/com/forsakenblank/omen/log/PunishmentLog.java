package com.forsakenblank.omen.log;

import com.forsakenblank.omen.core.OmenServer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Every warning, mute, kick and ban there ever was. */
public final class PunishmentLog {
	private final OmenServer omen;
	private final MonthlyLog log;
	private long recorded;

	public PunishmentLog(OmenServer omen) {
		this.omen = omen;
		this.log = new MonthlyLog(omen.folder.resolve("logs").resolve("punishments"), omen.io);
	}

	/** How many entries were added since the server started. */
	public long recorded() {
		return this.recorded;
	}

	public void record(PunishmentEntry entry) {
		this.log.add(entry.write());
		this.recorded++;
		this.omen.views.changed();
	}

	/**
	 * Reads newest first.
	 *
	 * @param player a name or UUID, or empty for everyone
	 */
	public CompletableFuture<List<PunishmentEntry>> read(String player, int skip, int limit) {
		return this.log.read(json -> {
			PunishmentEntry entry = PunishmentEntry.read(json);
			return entry != null && (player.isEmpty() || entry.target().equalsIgnoreCase(player) || entry.targetName().equalsIgnoreCase(player));
		}, skip, limit).thenApply(entries -> entries.stream().map(PunishmentEntry::read).toList());
	}
}
