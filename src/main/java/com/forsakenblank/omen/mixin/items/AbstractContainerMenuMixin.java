package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps Omen items out of anvils and everything else that would change them or use them up. */
@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin {
	@WrapOperation(method = {"doClick", "moveItemStackTo"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean omen$refuseSlot(Slot slot, ItemStack stack, Operation<Boolean> original) {
		return original.call(slot, stack) && !ItemRules.refusesSlot((AbstractContainerMenu) (Object) this, slot, stack);
	}

	/** An empty slot is not asked before. */
	@WrapOperation(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;safeInsert(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack omen$refuseInsert(Slot slot, ItemStack stack, int count, Operation<ItemStack> original) {
		return ItemRules.refusesSlot((AbstractContainerMenu) (Object) this, slot, stack) ? stack : original.call(slot, stack, count);
	}
}
