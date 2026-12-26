package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.event.arena.ArenaIdType;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

/** What is the same for all super weapons. Everything else belongs to each one, see {@link WeaponKind}. */
public final class WeaponSettings {
	public static final SettingPage PAGE = SettingPage.server("weapons", "Super weapons");
	private static final SettingGroup AMMO_GROUP = PAGE.group("weapon_ammo", "Ammo");
	private static final SettingGroup LIMITS = PAGE.group("weapon_limits", "Limits");

	public static final Setting<Integer> MOST_EXPLOSIVES = LIMITS.add(
		Setting.of("most_explosives", new WholeType(10, 10000), 1000)
			.name("Most explosives at once")
			.describe("How much TNT and how many skulls, arrows, lightning bolts, minecarts and wolves of super weapons can be in the world at the same time, of all players together. The rest waits for its turn, so nothing is lost.")
			.gameWide());

	public static final Setting<List<String>> BANNED_ARENAS = LIMITS.add(
		Setting.of("banned_arenas", new ListType<>("arena_list", ArenaIdType.INSTANCE, 100, id -> id), List.<String>of())
			.name("Arenas without super weapons")
			.describe("Super weapons cannot be used in these arenas or aimed at them, and what flies in from outside does nothing there. Typed as the ID of an arena.")
			.gameWide());

	/** SWP-07. Each weapon can have its own answer. */
	public static final Setting<Boolean> AMMO = AMMO_GROUP.add(
		Setting.of("ammo", BooleanType.INSTANCE, false)
			.name("Weapons need ammo")
			.describe("On: every shot takes something out of the inventory, such as 64 TNT. What it is can be changed for each weapon, and also if it follows this switch.")
			.gameWide()
			.onChange(omen -> omen.weapons.ammoChanged()));

	private WeaponSettings() {
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
