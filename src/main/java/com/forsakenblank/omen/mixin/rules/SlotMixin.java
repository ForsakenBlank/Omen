package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.ClickLimit;
import com.forsakenblank.omen.rules.ItemLimits;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(Slot.class)
abstract class SlotMixin {
	/** Taking something onto the cursor or into a bundle only takes as many as the player may carry. */
	@WrapMethod(method = "tryRemove")
	private Optional<ItemStack> omen$limitTaking(int count, int most, Player player, Operation<Optional<ItemStack>> original) {
		ClickLimit click = player instanceof ServerPlayer limited ? ClickLimit.of(limited) : null;

		if (click == null) {
			return original.call(count, most, player);
		}

		int allowed = ItemLimits.mayTake(click, (Slot) (Object) this, Math.min(count, most));
		return allowed <= 0 ? Optional.empty() : original.call(Math.min(count, allowed), most, player);
	}
}
