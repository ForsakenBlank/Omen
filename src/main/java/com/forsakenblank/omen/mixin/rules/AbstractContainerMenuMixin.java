package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.ClickLimit;
import com.forsakenblank.omen.rules.ItemLimits;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Item limits for everything that a player can do in a container. */
@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin implements ClickLimit.Holder {
	@Shadow
	@Final
	public NonNullList<Slot> slots;

	@Unique
	private @Nullable ClickLimit omen$currentClick;

	@Override
	public @Nullable ClickLimit omen$click() {
		return this.omen$currentClick;
	}

	@WrapMethod(method = "clicked")
	private void omen$limitClick(int slot, int button, ClickType type, Player player, Operation<Void> original) {
		if (!(player instanceof ServerPlayer limited) || !ItemLimits.applies(limited)) {
			original.call(slot, button, type, player);
			return;
		}

		Slot clicked = slot >= 0 && slot < this.slots.size() ? this.slots.get(slot) : null;
		ClickLimit click = new ClickLimit(limited, (AbstractContainerMenu) (Object) this, type, clicked);

		// Minecraft compares everything with the player's own game after every click, so that is put right by itself.
		if (ItemLimits.refuses(click, button)) {
			return;
		}

		this.omen$currentClick = click;

		try {
			original.call(slot, button, type, player);
		} finally {
			this.omen$currentClick = null;
		}
	}

	/** Every shift click goes through here, whatever the screen is. */
	@WrapMethod(method = "moveItemStackTo")
	private boolean omen$limitMove(ItemStack stack, int from, int to, boolean backwards, Operation<Boolean> original) {
		ClickLimit click = this.omen$currentClick;
		int most = click == null || stack.isEmpty() || from >= to ? stack.getCount() : ItemLimits.mayMove(click, stack, this.slots.get(from));

		if (most >= stack.getCount()) {
			return original.call(stack, from, to, backwards);
		}

		if (most <= 0) {
			return false;
		}

		ItemStack part = stack.split(most);
		boolean moved = original.call(part, from, to, backwards);
		// What found no place goes back to the rest.
		stack.grow(part.getCount());
		return moved;
	}
}
