package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.null_army.NullGear.Slot;
import com.forsakenblank.omen.setting.Choice;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Everything that has gear and numbers of its own: basic soldiers, each style, commanders and the boss. The IDs are in {@code null.json}. */
public enum NullKit implements Choice {
	SOLDIER("soldier", "Basic soldier", Set.of()),
	DIVER("diver", "Diver", Set.of(Slot.ELYTRA, Slot.MACE)),
	ARCHER("archer", "Archer", Set.of(Slot.BOW)),
	HEALER("healer", "Healer", Set.of()),
	CART("cart", "Cart user", Set.of()),
	/** These can have any style, so they have a place for everything. */
	COMMANDER("commander", "Commander", Set.of(Slot.ELYTRA, Slot.MACE, Slot.BOW)),
	BOSS("boss", "Boss", Set.of(Slot.ELYTRA, Slot.MACE, Slot.BOW));

	private final String id;
	private final String label;
	/** What it has a place for apart from what everyone has. */
	private final Set<Slot> special;

	NullKit(String id, String label, Set<Slot> special) {
		this.id = id;
		this.label = label;
		this.special = special;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	/** If it can have any style, so that it only carries what belongs to the one it has. */
	public boolean anyStyle() {
		return this == COMMANDER || this == BOSS;
	}

	/** The places that it has, in the order of the UI. */
	public List<Slot> slots() {
		return Stream.of(Slot.values()).filter(slot -> slot.style() == null || this.special.contains(slot)).toList();
	}

	/** The one for soldiers with this style. */
	static NullKit of(NullStyle style) {
		return switch (style) {
			case BASIC -> SOLDIER;
			case DIVER -> DIVER;
			case ARCHER -> ARCHER;
			case HEALER -> HEALER;
			case CART -> CART;
		};
	}
}
