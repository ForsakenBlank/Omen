package com.forsakenblank.omen.features.cloak;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/**
 * Chests count how many players have them open, and hidden players do not count. Someone who gets or loses a cloak while a
 * chest is open has to be taken out or put in, or the number would be wrong for good.
 */
final class OpenContainer {
	private OpenContainer() {
	}

	/** Must be called while the player still counts. */
	static void uncount(ServerPlayer player) {
		forEach(player, container -> container.stopOpen(player));
	}

	/** Must be called when the player counts again. */
	static void count(ServerPlayer player) {
		forEach(player, container -> container.startOpen(player));
	}

	private static void forEach(ServerPlayer player, Consumer<Container> action) {
		if (player.containerMenu == player.inventoryMenu) {
			return;
		}

		Set<Container> containers = Collections.newSetFromMap(new IdentityHashMap<>());

		for (Slot slot : player.containerMenu.slots) {
			if (slot.container != player.getInventory() && containers.add(slot.container)) {
				action.accept(slot.container);
			}
		}
	}
}
