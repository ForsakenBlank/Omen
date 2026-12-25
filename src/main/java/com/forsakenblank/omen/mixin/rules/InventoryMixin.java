package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.ItemLimits;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Inventory.class)
abstract class InventoryMixin {
	@Shadow
	@Final
	public Player player;

	/** Items from the ground, from blocks and from commands. The rest stays in the stack, like when the inventory is full. */
	@WrapMethod(method = "add(Lnet/minecraft/world/item/ItemStack;)Z")
	private boolean omen$limitAdding(ItemStack stack, Operation<Boolean> original) {
		if (stack.isEmpty() || !(this.player instanceof ServerPlayer limited) || !ItemLimits.applies(limited)) {
			return original.call(stack);
		}

		int room = ItemLimits.room(limited, stack);

		if (room >= stack.getCount()) {
			return original.call(stack);
		}

		if (room <= 0) {
			return false;
		}

		ItemStack part = stack.split(room);
		boolean added = original.call(part);
		stack.grow(part.getCount());
		return added;
	}
}
