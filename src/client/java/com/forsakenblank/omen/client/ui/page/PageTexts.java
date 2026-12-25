package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.ui.Times;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;

import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Small things that several admin pages say or do in the same way. */
final class PageTexts {
	private PageTexts() {
	}

	/** How a player is called in a command. Only names of players who are online are certain. */
	static String argument(UUID id, String name) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		PlayerInfo online = connection == null ? null : connection.getPlayerInfo(name);
		return online != null && online.getProfile().id().equals(id) ? name : id.toString();
	}

	/** Everything there is to know about a player in one line. */
	static Component describe(View.PlayerInfo player, List<View.RoleTag> roles) {
		MutableComponent text = Component.empty().append(player.online() ? Text.tr("ui.player.online", "Online") : Text.tr("ui.player.offline", "Offline"));

		if (player.lock().isPresent()) {
			text.append(", ").append(Text.bad(Text.tr("ui.player.locked", "locked down")));
		}

		if (player.frozen().isPresent()) {
			text.append(", ").append(Text.bad(Text.tr("ui.player.frozen", "frozen")));
		}

		if (player.owner()) {
			text.append(", ").append(Text.tr("ui.player.owner", "owner"));
		}

		player.look().ifPresent(look -> text.append(", ").append(look));
		List<View.RoleTag> own = roles.stream().filter(role -> player.roles().contains(role.id())).toList();

		if (!own.isEmpty()) {
			text.append(", ");

			for (int i = 0; i < own.size(); i++) {
				text.append(i == 0 ? "" : " + ").append(own.get(i).displayName());
			}
		}

		return text;
	}

	static Component describeFrozen(View.LockInfo lock) {
		return Text.tr("ui.freeze.since", "Frozen by %s since %s", lock.by(), Times.date(lock.since()));
	}

	static Component describe(View.LockInfo lock) {
		return Text.tr("ui.lockdown.since", "Locked down by %s since %s", lock.by(), Times.date(lock.since()));
	}
}
