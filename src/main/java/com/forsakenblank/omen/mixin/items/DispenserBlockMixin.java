package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DispenserBlock.class)
abstract class DispenserBlockMixin {
	@Shadow
	@Final
	private static DefaultDispenseItemBehavior DEFAULT_BEHAVIOR;

	/** Drops it like any item, instead of shooting or placing it. */
	@Inject(method = "getDispenseMethod", at = @At("HEAD"), cancellable = true)
	private void omen$onlyDrop(Level level, ItemStack stack, CallbackInfoReturnable<DispenseItemBehavior> callback) {
		if (ItemRules.isOmenItem(stack)) {
			callback.setReturnValue(DEFAULT_BEHAVIOR);
		}
	}
}
