package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.Trick;
import com.forsakenblank.omen.setting.Choice;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

/** NUL-13: a role that a null member has on top of its rank. What it wears and carries is in its {@link NullKit}. */
public enum NullStyle implements Choice {
	/** With sword and shield, like soldiers always did. */
	BASIC("basic", "Basic", null),
	/** With elytra and mace, from above. */
	DIVER("diver", "Diver", Trick.DIVE),
	ARCHER("archer", "Archer", Trick.SHOOT),
	/** With splash potions for its own side. */
	HEALER("healer", "Healer", Trick.HEAL),
	/** With TNT minecarts. */
	CART("cart", "Cart user", Trick.CARTS);

	/** Every one that somebody has to ask for. */
	public static final List<NullStyle> SPECIAL = Stream.of(values()).filter(style -> style != BASIC).toList();

	private final String id;
	private final String label;
	private final @Nullable Trick trick;

	NullStyle(String id, String label, @Nullable Trick trick) {
		this.id = id;
		this.label = label;
		this.trick = trick;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	/** What someone with this rank and style knows. */
	Set<Trick> tricks(NullRank rank) {
		Set<Trick> all = EnumSet.noneOf(Trick.class);
		all.addAll(rank.tricks());

		if (this.trick != null) {
			all.add(this.trick);
		}

		return all;
	}
}
