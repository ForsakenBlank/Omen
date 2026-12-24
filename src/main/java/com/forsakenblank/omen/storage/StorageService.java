package com.forsakenblank.omen.storage;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.mixin.storage.MinecraftServerAccessor;
import com.forsakenblank.omen.mixin.storage.PlayerListAccessor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * Keeps the files of players in step with the files of what they trade items with. When only one of the two were saved
 * before a crash, items would be in both or in neither. So whenever Minecraft saves a player, everything they have open is
 * saved in the same moment, and closing something that changed saves the player.
 */
public final class StorageService {
	private final OmenServer omen;
	private boolean saving;
	private boolean savesHostAfter;

	public StorageService(OmenServer omen) {
		this.omen = omen;
	}

	/** Saves a player now, with everything they trade items with. */
	public void saveNow(ServerPlayer player) {
		this.savesHostAfter = true;

		try {
			// Comes back in saving, through the mixin.
			((PlayerListAccessor) this.omen.server.getPlayerList()).omen$save(player);
		} finally {
			this.savesHostAfter = false;
		}

		this.saveHost();
	}

	/** Minecraft saves this player right now. */
	public void saving(ServerPlayer player) {
		if (this.saving) {
			return;
		}

		Set<ServerPlayer> together = this.together(player);
		List<StorageMenu> open = together.stream().map(StorageService::menu).filter(menu -> menu != null).toList();

		if (open.stream().noneMatch(StorageMenu::isUnsaved)) {
			return;
		}

		this.saving = true;

		try {
			for (ServerPlayer other : together) {
				if (other != player) {
					((PlayerListAccessor) this.omen.server.getPlayerList()).omen$save(other);
				}
			}

			open.stream().filter(StorageMenu::isUnsaved).forEach(StorageMenu::saveContents);

			if (!this.savesHostAfter) {
				this.saveHost();
			}
		} finally {
			this.saving = false;
		}
	}

	/** In singleplayer, the host is loaded from {@code level.dat} and not from their own file. */
	private void saveHost() {
		CompoundTag host = this.omen.server.getPlayerList().getSingleplayerData();

		if (host != null) {
			((MinecraftServerAccessor) this.omen.server).omen$getStorageSource().saveDataTag(this.omen.server.registryAccess(), this.omen.server.getWorldData(), host);
		}
	}

	/** This player, and everyone who trades items with them in any number of steps. */
	private Set<ServerPlayer> together(ServerPlayer first) {
		Set<ServerPlayer> found = new LinkedHashSet<>(List.of(first));
		Deque<ServerPlayer> left = new ArrayDeque<>(found);
		List<ServerPlayer> online = this.omen.server.getPlayerList().getPlayers();

		if (menu(first) == null && online.stream().allMatch(player -> menu(player) == null)) {
			return found;
		}

		while (!left.isEmpty()) {
			ServerPlayer player = left.poll();

			for (ServerPlayer other : online) {
				if (!found.contains(other) && areLinked(player, other)) {
					found.add(other);
					left.add(other);
				}
			}
		}

		return found;
	}

	private static boolean areLinked(ServerPlayer one, ServerPlayer two) {
		StorageMenu first = menu(one);
		StorageMenu second = menu(two);
		return first != null && first.carrier() == two
			|| second != null && second.carrier() == one
			|| first != null && second != null && first.storage() == second.storage();
	}

	private static @Nullable StorageMenu menu(ServerPlayer player) {
		return player.containerMenu instanceof StorageMenu menu ? menu : null;
	}

	/** Closes the screen of Omen that a player has open, if there is one. Everything in it goes to where it belongs. */
	public static void close(ServerPlayer player) {
		if (player.containerMenu instanceof OmenMenu) {
			player.closeContainer();
		}
	}
}
