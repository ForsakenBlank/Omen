package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.null_army.NullForce;
import com.forsakenblank.omen.null_army.NullStyle;

import java.util.List;
import java.util.Map;

/** The ready made super weapons that every world starts with. Admins can change and delete them, and make new ones from them. */
public final class Arsenal {
	/** Ones that are added here later also show up in worlds that have weapons already. */
	public static final List<ItemStore.Ready> READY = List.of(
		cannon("nuke_shot", "Nuke shot", StrikeShape.NUKE),
		cannon("stab_shot", "Stab shot", StrikeShape.STAB),
		cannon("line_shot", "Line shot", StrikeShape.LINE),
		cannon("scatter_shot", "Scatter shot", StrikeShape.SCATTER),
		new ItemStore.Ready("wither_skull_cannon", "Wither skull cannon", ItemKinds.SKULLS, values -> { }),
		new ItemStore.Ready("arrow_storm", "Arrow storm", ItemKinds.ARROW_STORM, values -> { }),
		new ItemStore.Ready("lightning_storm", "Lightning storm", ItemKinds.LIGHTNING_STORM, values -> { }),
		new ItemStore.Ready("wolf_shot", "Wolf shot", ItemKinds.WOLVES, values -> { }),
		new ItemStore.Ready("portal_barrage", "Portal barrage", ItemKinds.PORTAL_BARRAGE, values -> { }),
		new ItemStore.Ready("null_horn", "Null horn", ItemKinds.NULL_HORN, values -> { }),
		new ItemStore.Ready("null_rod", "Null rod", ItemKinds.NULL_ROD, values -> { }),
		// One of each fighting style.
		new ItemStore.Ready("null_war_horn", "Null war horn", ItemKinds.NULL_HORN,
			values -> ItemKinds.NULL_HORN.fill(values, new NullForce(6, 1, Map.of(NullStyle.DIVER, 1, NullStyle.ARCHER, 1, NullStyle.HEALER, 1, NullStyle.CART, 1)))));

	private Arsenal() {
	}

	private static ItemStore.Ready cannon(String id, String name, StrikeShape shape) {
		return new ItemStore.Ready(id, name, ItemKinds.ORBITAL, values -> ItemKinds.ORBITAL.fill(values, shape));
	}
}
