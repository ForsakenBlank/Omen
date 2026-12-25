package com.forsakenblank.omen.items;

import com.forsakenblank.omen.weapon.OrbitalCannon;
import com.forsakenblank.omen.weapon.SkullCannon;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/** Every kind of Omen item. Filled while the game starts. */
public final class ItemKinds {
	private static final Map<String, ItemKind> KINDS = new LinkedHashMap<>();

	public static final AbilityItem ABILITY = register(new AbilityItem());
	public static final OrbitalCannon ORBITAL = register(new OrbitalCannon());
	public static final SkullCannon SKULLS = register(new SkullCannon());

	private ItemKinds() {
	}

	public static <K extends ItemKind> K register(K kind) {
		if (KINDS.putIfAbsent(kind.id(), kind) != null) {
			throw new IllegalStateException("Item kind " + kind.id() + " exists twice");
		}

		return kind;
	}

	public static Collection<ItemKind> all() {
		return Collections.unmodifiableCollection(KINDS.values());
	}

	public static @Nullable ItemKind get(String id) {
		return KINDS.get(id);
	}
}
