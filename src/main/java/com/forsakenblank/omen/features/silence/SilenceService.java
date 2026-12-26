package com.forsakenblank.omen.features.silence;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.DurationType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

/** Who cannot use abilities for now. Stays through relogging, so that leaving does not end it, and is gone after a restart. */
public final class SilenceService {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;

	private final OmenServer omen;
	/** The tick at which each silence is over. */
	private final Map<UUID, Long> until = new HashMap<>();

	public SilenceService(OmenServer omen) {
		this.omen = omen;
	}

	/** Silences someone. A silence that is on already starts over and does not add up. */
	public void silence(ServerPlayer player, long time, boolean endsAbilities) {
		this.until.put(player.getUUID(), this.omen.scheduler.now() + Math.max(1, time / MILLISECONDS_PER_TICK));

		if (endsAbilities) {
			this.omen.features.silenced(player);
		}

		player.sendSystemMessage(Text.bad(Text.tr("silence.silenced", "You are silenced. You cannot use abilities for %s.", DurationType.secondsLeft(time))));
		this.show(player, time);
	}

	public void requireNotSilenced(UUID player) throws RefusedException {
		long left = this.left(player);

		if (left > 0) {
			throw new RefusedException(Text.tr("silence.refused", "You are silenced for %s more.", DurationType.secondsLeft(left)));
		}
	}

	/** In milliseconds. */
	private long left(UUID player) {
		Long end = this.until.get(player);
		return end == null ? 0 : Math.max(0, (end - this.omen.scheduler.now()) * MILLISECONDS_PER_TICK);
	}

	private void show(ServerPlayer player, long left) {
		player.displayClientMessage(Text.bad(Text.tr("silence.left", "Silenced for %s", DurationType.secondsLeft(left))), true);
	}

	public void tick() {
		if (this.until.isEmpty() || this.omen.scheduler.now() % TICKS_PER_SECOND != 0) {
			return;
		}

		var entries = this.until.entrySet().iterator();

		while (entries.hasNext()) {
			var entry = entries.next();
			ServerPlayer player = this.omen.server.getPlayerList().getPlayer(entry.getKey());
			long left = (entry.getValue() - this.omen.scheduler.now()) * MILLISECONDS_PER_TICK;

			if (left <= 0) {
				entries.remove();

				if (player != null) {
					player.displayClientMessage(Text.tr("silence.over", "You can use abilities again."), true);
				}
			} else if (player != null) {
				this.show(player, left);
			}
		}
	}
}
