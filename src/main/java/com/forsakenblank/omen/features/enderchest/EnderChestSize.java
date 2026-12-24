package com.forsakenblank.omen.features.enderchest;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.features.inventoryview.InventoryViewMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.PlayerEnderChestContainer;

/**
 * How many rows Ender Chests have. The items of all rows are always kept in the player's own data, next to the normal ones.
 * Rows that are not shown can only not be opened.
 */
public final class EnderChestSize {
	public static final int FEWEST = 3;
	public static final int MOST = 6;
	public static final int MOST_SLOTS = MOST * 9;

	private EnderChestSize() {
	}

	public static int rows() {
		OmenServer omen = OmenServer.get();
		return omen == null ? FEWEST : omen.settings.get(ServerSettings.ENDER_CHEST_ROWS);
	}

	public static MenuType<ChestMenu> menuType(int rows) {
		return switch (rows) {
			case 3 -> MenuType.GENERIC_9x3;
			case 4 -> MenuType.GENERIC_9x4;
			case 5 -> MenuType.GENERIC_9x5;
			case 6 -> MenuType.GENERIC_9x6;
			default -> throw new IllegalArgumentException("No Ender Chest has " + rows + " rows");
		};
	}

	/** The setting changed. Whoever has an Ender Chest open can open it again with the new size. */
	public static void changed(OmenServer omen) {
		for (ServerPlayer player : omen.server.getPlayerList().getPlayers()) {
			boolean own = player.containerMenu instanceof ChestMenu chest && chest.getContainer() instanceof PlayerEnderChestContainer;

			if (own || player.containerMenu instanceof InventoryViewMenu view && view.isEnderChest()) {
				player.closeContainer();
			}
		}
	}
}
