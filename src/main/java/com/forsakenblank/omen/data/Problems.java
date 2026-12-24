package com.forsakenblank.omen.data;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerPlayer;

/** File problems found while loading. They go in the log, and the owner sees them when joining. */
public final class Problems {
	private static final int MAX_SHOWN = 5;

	private final List<String> found = new ArrayList<>();

	public void report(String problem) {
		Omen.LOGGER.error(problem);
		this.found.add(problem);
	}

	public void show(ServerPlayer player) {
		if (this.found.isEmpty()) {
			return;
		}

		player.sendSystemMessage(Text.bad(Text.tr("problems.title", "Omen had problems with its saved files:")));

		for (String problem : this.found.subList(0, Math.min(MAX_SHOWN, this.found.size()))) {
			player.sendSystemMessage(Text.muted(Text.plain("- " + problem)));
		}

		if (this.found.size() > MAX_SHOWN) {
			player.sendSystemMessage(Text.muted(Text.tr("problems.more", "And %s more. See the server log.", this.found.size() - MAX_SHOWN)));
		}
	}
}
