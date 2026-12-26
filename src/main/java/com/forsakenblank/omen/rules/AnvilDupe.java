package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** RUL-19: an item can come out of an anvil twice, when the anvil breaks and the inventory is full. */
public final class AnvilDupe {
	private static final int PERCENT = 100;

	private AnvilDupe() {
	}

	/**
	 * An anvil just broke.
	 *
	 * @param taken what the player took out of it
	 */
	public static void broke(ServerPlayer player, ServerLevel level, BlockPos anvil, ItemStack taken) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || taken.isEmpty() || !omen.settings.get(RuleSettings.ANVIL_DUPE) || player.getInventory().getFreeSlot() >= 0
			|| player.getRandom().nextInt(PERCENT) >= omen.settings.get(RuleSettings.ANVIL_DUPE_CHANCE)
			|| omen.trackers.stream().anyMatch(tracker -> !tracker.hasRoomFor(taken))) {
			return;
		}

		ItemEntity copy = new ItemEntity(level, anvil.getX() + 0.5, anvil.getY() + 0.25, anvil.getZ() + 0.5, taken.copy());
		copy.setDefaultPickUpDelay();
		level.addFreshEntity(copy);
	}
}
