package com.forsakenblank.omen.client.ui.layer;

import java.util.List;

import net.minecraft.network.chat.Component;

/**
 * One line of a {@link Menu}.
 *
 * @param marked  shows it as the current choice
 * @param submenu what opens next to it. Without lines, it runs the action instead
 */
public record MenuItem(Component label, boolean marked, List<MenuItem> submenu, Runnable action) {
	public static MenuItem of(Component label, Runnable action) {
		return new MenuItem(label, false, List.of(), action);
	}

	public static MenuItem choice(Component label, boolean marked, Runnable action) {
		return new MenuItem(label, marked, List.of(), action);
	}

	public static MenuItem more(Component label, List<MenuItem> submenu) {
		return new MenuItem(label, false, submenu, () -> { });
	}
}
