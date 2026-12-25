package com.forsakenblank.omen.items;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.LinesType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;

import net.minecraft.world.item.Item;

/** The settings that every saved item has, whatever it does. */
public final class ItemSettings {
	public static final LinesType LORE = new LinesType(10, 100);
	private static final int MOST_USES = 1_000_000;

	public final Setting<Item> item;
	public final Setting<List<String>> lore;
	public final Setting<Boolean> glint;
	public final Setting<Integer> uses;
	public final Setting<Boolean> needsPermission;

	/** @param item the vanilla item that is used when nothing else is picked */
	ItemSettings(SettingPage page, Item item) {
		SettingGroup look = page.group("look", "Look");
		this.item = look.add(Setting.of("item", RegistryType.ITEM, item)
			.name("Item")
			.describe("The vanilla item it is made of. It never does what that item normally does."));
		this.lore = look.add(Setting.of("lore", LORE, List.<String>of())
			.name("Lore")
			.describe("Text under the name, with | between two lines. What it does and how many uses are left is added by itself."));
		this.glint = look.add(Setting.of("glint", BooleanType.INSTANCE, false)
			.name("Glint")
			.describe("Shines like something enchanted."));

		SettingGroup use = page.group("use", "Use");
		this.uses = use.add(Setting.of("uses", new WholeType(0, MOST_USES), 1)
			.name("Uses")
			.describe("How often one item can be used before it breaks. 0 is no limit."));
		this.needsPermission = use.add(Setting.of("needs_permission", BooleanType.INSTANCE, false)
			.name("Needs the permission")
			.describe("Off: anyone who holds it can use it. On: only people who have the permission for what is inside."));
	}
}
