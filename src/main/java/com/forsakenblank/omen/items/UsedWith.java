package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.Choice;

import net.minecraft.network.chat.Component;

/** Which clicks use an item. */
public enum UsedWith implements Choice {
	RIGHT("right", "Right click"),
	LEFT("left", "Left click"),
	BOTH("both", "Both");

	private final String id;
	private final String label;

	UsedWith(String id, String label) {
		this.id = id;
		this.label = label;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	public boolean has(ItemClick click) {
		return switch (this) {
			case RIGHT -> click == ItemClick.RIGHT;
			case LEFT -> click == ItemClick.LEFT;
			case BOTH -> true;
		};
	}

	/** For the lore of an item. */
	public Component describe() {
		return switch (this) {
			case RIGHT -> ItemClick.RIGHT.displayName();
			case LEFT -> ItemClick.LEFT.displayName();
			case BOTH -> Text.tr("items.click.any", "Any click");
		};
	}
}
