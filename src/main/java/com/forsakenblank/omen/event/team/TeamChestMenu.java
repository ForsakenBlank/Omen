package com.forsakenblank.omen.event.team;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.storage.StorageMenu;

import java.util.function.BooleanSupplier;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/** A team chest that is open. Looks like a double chest to every game, with or without Omen. */
final class TeamChestMenu extends ChestMenu implements StorageMenu {
	private final OmenServer omen;
	private final ServerPlayer player;
	private final TeamChest chest;
	private final BooleanSupplier allowed;
	private boolean closed;

	TeamChestMenu(int id, Inventory inventory, OmenServer omen, ServerPlayer player, TeamChest chest, BooleanSupplier allowed) {
		super(MenuType.GENERIC_9x6, id, inventory, chest, TeamChest.SLOTS / 9);
		this.omen = omen;
		this.player = player;
		this.chest = chest;
		this.allowed = allowed;
	}

	@Override
	public Object storage() {
		return this.chest;
	}

	@Override
	public boolean isUnsaved() {
		return this.chest.dirty && !this.chest.gone;
	}

	@Override
	public void saveContents() {
		this.omen.teamChests.save(this.chest);
	}

	/** Closes by itself when the player leaves the team or loses access. */
	@Override
	public boolean stillValid(Player viewer) {
		return !this.closed && viewer.isAlive() && !this.chest.gone && this.allowed.getAsBoolean();
	}

	@Override
	public void removed(Player viewer) {
		// Puts what is on the cursor back in the inventory.
		super.removed(viewer);

		if (this.closed) {
			return;
		}

		this.closed = true;

		if (this.isUnsaved()) {
			this.omen.storage.saveNow(this.player);
		}
	}
}
