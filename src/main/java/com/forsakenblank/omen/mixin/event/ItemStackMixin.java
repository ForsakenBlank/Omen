package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.ArenaRules;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Shadow
	public abstract Item getItem();

	/** Comes after the block had its turn, so chests and doors in an arena still open. */
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void omen$protectArenas(UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
		if (ArenaRules.refusesUse(context, this.getItem())) {
			callback.setReturnValue(InteractionResult.FAIL);
		}
	}
}
