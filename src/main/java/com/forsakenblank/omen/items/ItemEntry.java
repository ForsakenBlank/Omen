package com.forsakenblank.omen.items;

/** Something saved that Omen items are made from. The items only know its key, so changing it changes all of them. */
public interface ItemEntry {
	ItemKind kind();

	/** What it is called in commands. Two kinds can have the same one. */
	String id();

	/** What is on the items. Never used again after this was deleted, so that old items do not come back to life as something else. */
	String key();

	String name();

	/** Goes up when anything about the look or the uses changes. Items with another number are made again when someone has them. */
	int revision();

	ItemLook look();

	/** How often one item can be used. 0 is no limit. */
	int uses();

	/** How long someone has to wait after using one of these, in milliseconds. 0 when the item has no cooldown of its own. */
	long cooldown();

	/** The kind and the ID, such as {@code ability.blink_stick}. */
	default String ref() {
		return this.kind().id() + "." + this.id();
	}
}
