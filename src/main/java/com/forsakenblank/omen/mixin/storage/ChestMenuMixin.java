package com.forsakenblank.omen.mixin.storage;

import com.forsakenblank.omen.features.enderchest.EnderChestSize;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChestMenu.class)
abstract class ChestMenuMixin {
	/** Opens an Ender Chest with as many rows as the setting says. */
	@Inject(method = "threeRows(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)Lnet/minecraft/world/inventory/ChestMenu;", at = @At("HEAD"), cancellable = true)
	private static void omen$enderChestRows(int id, Inventory inventory, Container container, CallbackInfoReturnable<ChestMenu> callback) {
		if (container instanceof PlayerEnderChestContainer && EnderChestSize.rows() != EnderChestSize.FEWEST) {
			callback.setReturnValue(new ChestMenu(EnderChestSize.menuType(EnderChestSize.rows()), id, inventory, container, EnderChestSize.rows()));
		}
	}
}
