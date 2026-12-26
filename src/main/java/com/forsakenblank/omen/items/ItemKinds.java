package com.forsakenblank.omen.items;

import com.forsakenblank.omen.null_army.NullHorn;
import com.forsakenblank.omen.null_army.NullRod;
import com.forsakenblank.omen.null_army.TotemOfNull;
import com.forsakenblank.omen.weapon.ArrowStorm;
import com.forsakenblank.omen.weapon.LightningStorm;
import com.forsakenblank.omen.weapon.OrbitalCannon;
import com.forsakenblank.omen.weapon.PortalBarrage;
import com.forsakenblank.omen.weapon.SkullCannon;
import com.forsakenblank.omen.weapon.WolfShot;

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
	public static final ArrowStorm ARROW_STORM = register(new ArrowStorm());
	public static final LightningStorm LIGHTNING_STORM = register(new LightningStorm());
	public static final WolfShot WOLVES = register(new WolfShot());
	public static final PortalBarrage PORTAL_BARRAGE = register(new PortalBarrage());
	public static final NullHorn NULL_HORN = register(new NullHorn());
	public static final NullRod NULL_ROD = register(new NullRod());
	public static final TotemOfNull TOTEM_OF_NULL = register(new TotemOfNull());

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
