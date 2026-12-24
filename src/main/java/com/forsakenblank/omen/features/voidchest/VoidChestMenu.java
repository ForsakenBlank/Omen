package com.forsakenblank.omen.features.voidchest;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.storage.StorageMenu;

import java.util.UUID;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/** A page that is open. Looks like a double chest to every game, with or without Omen. */
final class VoidChestMenu extends ChestMenu implements StorageMenu {
	private static final int ROWS = VoidPage.SLOTS / 9;

	private final OmenServer omen;
	private final Activation activation;
	private final UUID owner;
	private final VoidPage page;
	private boolean closed;

	VoidChestMenu(int id, Inventory inventory, Activation activation, UUID owner, VoidPage page) {
		super(MenuType.GENERIC_9x6, id, inventory, page, ROWS);
		this.omen = activation.omen();
		this.activation = activation;
		this.owner = owner;
		this.page = page;
	}

	@Override
	public Object storage() {
		return this.page;
	}

	@Override
	public boolean isUnsaved() {
		return this.page.dirty;
	}

	@Override
	public void saveContents() {
		this.omen.voidChests.save(this.owner, this.page);
	}

	/** Closes by itself when the player loses access. */
	@Override
	public boolean stillValid(Player player) {
		return !this.closed && player.isAlive() && this.omen.features.isStillAllowed(this.activation);
	}

	@Override
	public void removed(Player player) {
		// Puts what is on the cursor back in the inventory.
		super.removed(player);

		if (this.closed) {
			return;
		}

		this.closed = true;

		if (this.page.dirty) {
			this.omen.storage.saveNow(this.activation.player());
		}

		this.omen.voidChests.giveBack(this.owner, this.page);
	}
}
