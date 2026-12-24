package com.forsakenblank.omen.features.inventoryview;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.Container;

/** What a player who is online carries right now. */
record OnlineItems(OmenServer omen, ServerPlayer player) implements ViewedItems {
	@Override
	public NameAndId owner() {
		return this.player.nameAndId();
	}

	@Override
	public Container inventory() {
		return this.player.getInventory();
	}

	@Override
	public Container enderChest() {
		return this.player.getEnderChestInventory();
	}

	/** A player gets a new body with a new inventory after dying. What is put in the old one is lost. */
	@Override
	public boolean isCurrent() {
		return this.omen.server.getPlayerList().getPlayer(this.player.getUUID()) == this.player && this.player.isAlive() && !this.player.hasDisconnected();
	}

	@Override
	public void save() {
	}

	@Override
	public void letGo() {
	}
}
