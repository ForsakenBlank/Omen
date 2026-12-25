package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;

import org.spongepowered.asm.mixin.Mixin;

/** Goes around what the item limits do with a click, so that it sees what is left in the end. */
@Mixin(value = AbstractContainerMenu.class, priority = 1500)
abstract class AbstractContainerMenuMixin {
	/** All clicks in all screens come here. */
	@WrapMethod(method = "clicked")
	private void omen$logItems(int slot, int button, ClickType type, Player player, Operation<Void> original) {
		if (player instanceof ServerPlayer clicker) {
			BlockWatcher.click((AbstractContainerMenu) (Object) this, clicker, () -> original.call(slot, button, type, player));
		} else {
			original.call(slot, button, type, player);
		}
	}
}
