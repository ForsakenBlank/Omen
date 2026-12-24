package com.forsakenblank.omen.client.ui.tab;

import com.forsakenblank.omen.client.ui.widget.Group;
import com.forsakenblank.omen.client.ui.widget.UiButton;

import java.util.List;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** One of the tabs on the left of the Omen screen. */
public abstract class Tab extends Group {
	private final Component name;
	private final Item icon;

	protected Tab(Component name, Item icon) {
		this.name = name;
		this.icon = icon;
	}

	public final Component name() {
		return this.name;
	}

	public final Item icon() {
		return this.icon;
	}

	/** If the player has access to anything in here. */
	public boolean visible() {
		return true;
	}

	/** Buttons at the top right, next to the name of the tab. */
	public List<UiButton> buttons() {
		return List.of();
	}

	/** The player opened this tab, or what they have access to changed. */
	public void refresh() {
	}

	/** What gets the keyboard when the tab opens, from the outside to the inside. */
	public List<GuiEventListener> startFocus() {
		return List.of();
	}
}
