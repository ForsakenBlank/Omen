package com.forsakenblank.omen.rules;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;

import org.jspecify.annotations.Nullable;

/**
 * A click in a container while the player has item limits. Lives for exactly that click.
 *
 * @param slot what was clicked, or null when it was next to the slots
 */
public record ClickLimit(ServerPlayer player, AbstractContainerMenu menu, ClickType type, @Nullable Slot slot) {
	/** Every container menu has this, through a mixin. */
	public interface Holder {
		@Nullable ClickLimit omen$click();
	}

	/** The click that is going on now, or null when nothing limits it. */
	public static @Nullable ClickLimit of(ServerPlayer player) {
		return ((Holder) player.containerMenu).omen$click();
	}
}
