package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.ItemLimits;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shelves exchange items with the hand or the hotbar of a player. */
@Mixin(ShelfBlock.class)
abstract class ShelfBlockMixin {
	@Inject(method = "swapSingleItem", at = @At("HEAD"), cancellable = true)
	private static void omen$limitOne(ItemStack held, Player player, ShelfBlockEntity shelf, int slot, Inventory inventory, CallbackInfoReturnable<Boolean> callback) {
		ItemStack stored = shelf.getItem(slot);

		if (player instanceof ServerPlayer limited && !stored.isEmpty() && !ItemLimits.fitsAll(limited, List.of(stored), List.of(held))) {
			callback.setReturnValue(false);
		}
	}

	@Inject(method = "swapHotbar", at = @At("HEAD"), cancellable = true)
	private void omen$limitHotbar(Level level, BlockPos pos, Inventory inventory, CallbackInfoReturnable<Boolean> callback) {
		if (!(inventory.player instanceof ServerPlayer limited) || !ItemLimits.applies(limited)) {
			return;
		}

		List<ItemStack> coming = new ArrayList<>();

		for (BlockPos shelf : ((ShelfBlock) (Object) this).getAllBlocksConnectedTo(level, pos)) {
			if (level.getBlockEntity(shelf) instanceof ShelfBlockEntity items) {
				for (int slot = 0; slot < items.getContainerSize(); slot++) {
					coming.add(items.getItem(slot));
				}
			}
		}

		// They always change places with the last slots of the hotbar.
		List<ItemStack> leaving = new ArrayList<>();

		for (int slot = Math.max(0, Inventory.getSelectionSize() - coming.size()); slot < Inventory.getSelectionSize(); slot++) {
			leaving.add(inventory.getItem(slot));
		}

		if (!coming.isEmpty() && !ItemLimits.fitsAll(limited, coming, leaving)) {
			callback.setReturnValue(false);
		}
	}
}
