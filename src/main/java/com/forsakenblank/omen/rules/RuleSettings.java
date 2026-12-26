package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.CommandNameType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.EnchantmentCap;
import com.forsakenblank.omen.setting.EnchantmentCapType;
import com.forsakenblank.omen.setting.ItemAmount;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Moment;
import com.forsakenblank.omen.setting.MomentType;
import com.forsakenblank.omen.setting.RecipeIdType;
import com.forsakenblank.omen.setting.RegistryType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.alchemy.Potion;

/** The settings of everything that changes the rules of the game: RUL-04 to RUL-11, RUL-14 and RUL-16. */
public final class RuleSettings {
	/** With this many, nights are never skipped. */
	public static final int NEVER_SKIP = 101;
	private static final int MOST_ENTRIES = 256;
	private static final int MOST_RECIPES = 4000;
	private static final int MOST_STAGES = 50;

	public static final SettingPage COMBAT = SettingPage.server("combat", "Combat");
	public static final SettingPage ITEMS = SettingPage.server("items", "Items and recipes");
	public static final SettingPage ENCHANTMENTS = SettingPage.server("enchantments", "Enchantments");
	public static final SettingPage WORLD = SettingPage.server("world", "World and dimensions");
	public static final SettingPage COMMANDS = SettingPage.server("commands", "Commands");

	private static final SettingGroup MECHANICS = COMBAT.group("mechanics", "Vanilla mechanics");
	private static final SettingGroup GRACE = COMBAT.group("grace", "Grace period");
	private static final SettingGroup MACES = ITEMS.group("maces", "Maces");
	private static final SettingGroup LIMITS = ITEMS.group("item_limits", "Item limits");
	private static final SettingGroup DUPE = ITEMS.group("anvil_dupe", "Anvil dupe");
	private static final SettingGroup RECIPES = ITEMS.group("recipes", "Recipes");
	private static final SettingGroup CAPS = ENCHANTMENTS.group("enchantment_caps", "Enchantment caps");
	private static final SettingGroup DIMENSIONS = WORLD.group("dimensions", "Dimension locks");
	private static final SettingGroup BORDER = WORLD.group("border", "World border");
	private static final SettingGroup TIME = WORLD.group("time", "Sleep, time and weather");
	private static final SettingGroup CHEATS = COMMANDS.group("cheats", "Commands and cheats");

	// RUL-04

	public static final Setting<Boolean> TOTEMS = mechanic("totems", "Totems of Undying", "Off means that a totem does not save anyone, and is not used up.");
	public static final Setting<Boolean> PEARLS = mechanic("ender_pearls", "Ender pearls", "Off means that they cannot be thrown. Pearls that were thrown before do nothing when they land.");
	public static final Setting<Boolean> ELYTRA = mechanic("elytra", "Elytra", "Off means that nobody can glide. Whoever is gliding falls. Elytra can still be worn.");
	public static final Setting<Boolean> SHIELDS = mechanic("shields", "Shields", "Off means that nothing can be blocked with a shield.");
	public static final Setting<Boolean> CRYSTALS = mechanic("end_crystals", "End crystals", "Off means that they cannot be placed, and that placed ones break without an explosion. The ones on the towers of the End stay normal. The dragon cannot be brought back while this is off.");
	public static final Setting<Boolean> ANCHORS = mechanic("respawn_anchors", "Respawn anchors", "Off means that players cannot charge or use them, so they do not explode and set no spawn point. Who already has a spawn point at one keeps it.");
	public static final Setting<Boolean> MACE_HITS = mechanic("mace_hits", "Maces", "Off means that players cannot hit with a mace. For how many there can be, see Items and recipes.");

	public static final Setting<List<Potion>> POTIONS_OFF = MECHANICS.add(
		Setting.of("potions_off", new ListType<>("potion_list", RegistryType.POTION, MOST_ENTRIES, potion -> potion), List.<Potion>of())
			.name("Potions that are off")
			.describe("These cannot be drunk or thrown, and arrows with them are normal arrows. The normal, long and strong kind of a potion are three different ones.")
			.gameWide());

	// RUL-10

	public static final Setting<Long> GRACE_TIME = GRACE.add(
		Setting.of("grace_time", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(365)), TimeUnit.MINUTES.toMillis(10))
			.name("Length of a grace period")
			.describe("Used when one is started without a time. Start it under Admin, Grace period, or with /omen grace start.")
			.gameWide()
			.onChange(omen -> omen.views.changed()));

	public static final Setting<Boolean> GRACE_POPUP = GRACE.add(
		Setting.of("grace_popup", BooleanType.INSTANCE, true)
			.name("Text at the start and end")
			.describe("Shows everyone a large text with a sound when a grace period starts and ends. The bar with the time is always there.")
			.gameWide());

	// RUL-05

	/** 0 is no limit. */
	public static final Setting<Integer> MACE_LIMIT = MACES.add(
		Setting.of("mace_limit", new WholeType(0, 10000), 0)
			.name("Mace limit")
			.describe("No more maces can be crafted, by hand or in a crafter, when there are this many. 0 is no limit. Maces from before Omen count once they are seen, which is when a player has them or the place where they are gets loaded. See Admin, Mace tracker.")
			.gameWide()
			.onChange(omen -> omen.maces.limitChanged()));

	// RUL-06

	public static final Setting<List<ItemAmount>> ITEM_LIMITS = LIMITS.add(
		Setting.of("item_limits", ListType.itemAmounts(MOST_ENTRIES), List.<ItemAmount>of())
			.name("Most that one player can carry")
			.describe("What is in shulker boxes and bundles counts too. The rest stays on the ground or in the container. Nothing is taken from players who already have more, but they cannot get any more of it. Players in creative mode are free of this."));

	// RUL-08

	public static final Setting<List<Identifier>> RECIPES_OFF = RECIPES.add(
		Setting.of("recipes_off", new ListType<>("recipe_list", RecipeIdType.INSTANCE, MOST_RECIPES, id -> id), List.<Identifier>of())
			.name("Recipes that are off")
			.describe("Nothing can be made with these, by hand, in crafters, furnaces, campfires, stonecutters and smithing tables.")
			.gameWide()
			.onChange(omen -> omen.recipes.listChanged()));

	// RUL-19

	public static final Setting<Boolean> ANVIL_DUPE = DUPE.add(
		Setting.of("anvil_dupe", BooleanType.INSTANCE, false)
			.name("Anvil dupe")
			.describe("For fun and anarchy servers. When an anvil breaks while someone takes something out of it, and their inventory is full, there is a chance that the item exists twice. The second one falls out of the broken anvil.")
			.gameWide());

	public static final Setting<Integer> ANVIL_DUPE_CHANCE = DUPE.add(
		Setting.of("anvil_dupe_chance", new WholeType(1, 100), 10)
			.name("Chance of the anvil dupe")
			.describe("In percent, for every time that an anvil breaks with a full inventory. It never makes more maces or super weapons than their limits allow.")
			.gameWide());

	// RUL-07

	public static final Setting<List<EnchantmentCap>> ENCHANTMENT_CAPS = CAPS.add(
		Setting.of("caps", new ListType<>("enchantment_cap_list", EnchantmentCapType.INSTANCE, MOST_ENTRIES, EnchantmentCap::enchantment), List.<EnchantmentCap>of())
			.name("Highest levels")
			.describe("0 bans an enchantment. Levels above the normal one are reached by combining two of the same level in an anvil, or with /enchant. Enchanting tables, loot and villagers never go above the normal one.")
			.gameWide()
			.onChange(omen -> omen.enchantments.changed()));

	public static final Setting<ExistingItems> EXISTING_ITEMS = CAPS.add(
		Setting.of("existing_items", new ChoiceType<>(ExistingItems.class), ExistingItems.KEPT)
			.name("Items that are above it already")
			.describe("Keep: only new enchantments follow the highest levels. Lower: everything that players carry, have in their Ender Chest or look at in a container is lowered. That cannot be undone.")
			.gameWide()
			.onChange(omen -> omen.enchantments.changed()));

	// RUL-09

	public static final Setting<Boolean> NETHER_LOCKED = DIMENSIONS.add(
		Setting.of("nether_locked", BooleanType.INSTANCE, false)
			.name("Lock the Nether")
			.describe("Nothing and nobody can go in until this is off again, or until the date below.")
			.gameWide());

	public static final Setting<Moment> NETHER_OPENS = DIMENSIONS.add(
		Setting.of("nether_opens", MomentType.INSTANCE, Moment.NONE)
			.name("The Nether opens at")
			.describe("Opens the locked Nether by itself, with a countdown in chat. A date and time on the clock of the server, such as 2026-01-31 18:00, or \"in 2h\". With none it stays locked until an admin opens it.")
			.gameWide());

	public static final Setting<Boolean> END_LOCKED = DIMENSIONS.add(
		Setting.of("end_locked", BooleanType.INSTANCE, false)
			.name("Lock the End")
			.describe("Nothing and nobody can go in until this is off again, or until the date below.")
			.gameWide());

	public static final Setting<Moment> END_OPENS = DIMENSIONS.add(
		Setting.of("end_opens", MomentType.INSTANCE, Moment.NONE)
			.name("The End opens at")
			.describe("The same as for the Nether.")
			.gameWide());

	public static final Setting<Boolean> ANNOUNCE_DIMENSIONS = DIMENSIONS.add(
		Setting.of("announce_dimensions", BooleanType.INSTANCE, true)
			.name("Announcements")
			.describe("Tells everyone when a dimension gets locked or opens, and counts down to the date.")
			.gameWide());

	public static final Setting<Boolean> SEND_OUT = DIMENSIONS.add(
		Setting.of("send_out", BooleanType.INSTANCE, true)
			.name("Send players out")
			.describe("Players who are in a dimension while it is locked go to their spawn point. Off lets them stay until they leave.")
			.gameWide());

	public static final Setting<Boolean> ENTER_LOCKED = DIMENSIONS.add(
		Setting.of("enter_locked", BooleanType.INSTANCE, false)
			.name("Can go in anyway")
			.describe("For roles or players that locks do not count for. Admins can always go in unless this is off for them.")
			.forAdmins(true));

	// RUL-11

	public static final Setting<Boolean> BORDER_EVERYWHERE = BORDER.add(
		Setting.of("border_everywhere", BooleanType.INSTANCE, true)
			.name("In every dimension")
			.describe("The border of Omen has the same size in the Nether and the End. Off only changes the one of the Overworld.")
			.gameWide());

	public static final Setting<List<BorderStage>> BORDER_STAGES = BORDER.add(
		// Two stages can be the same, so nothing is a double.
		Setting.of("border_stages", new ListType<>("border_stage_list", BorderStageType.INSTANCE, MOST_STAGES, stage -> new Object()), List.<BorderStage>of())
			.name("Stages")
			.describe("What happens after each other: how long to wait, the new size in blocks, and how long it takes to get there. \"10m 500 5m\" waits 10 minutes and then goes to 500 blocks in 5 minutes. Start them under Admin, World border.")
			.gameWide()
			.onChange(omen -> omen.views.changed()));

	public static final Setting<Boolean> ANNOUNCE_BORDER = BORDER.add(
		Setting.of("announce_border", BooleanType.INSTANCE, true)
			.name("Announce stages")
			.describe("Tells everyone a minute before a stage starts, and when it does.")
			.gameWide());

	// RUL-14

	public static final Setting<Integer> SLEEP_PERCENTAGE = TIME.add(
		Setting.of("sleep_percentage", new WholeType(0, NEVER_SKIP), 100)
			.name("Players needed to skip the night")
			.describe("Percentage of players in the Overworld that have to sleep. With 0 one is enough, and with 101 the night is never skipped. At 100 the game rule of Minecraft counts.")
			.gameWide()
			.onChange(omen -> omen.clock.changed()));

	public static final Setting<LockedTime> LOCKED_TIME = TIME.add(
		Setting.of("locked_time", new ChoiceType<>(LockedTime.class), LockedTime.OFF)
			.name("Locked time")
			.describe("Keeps the sun where it is. \"As it is now\" stops it at the moment this is picked.")
			.gameWide()
			.onChange(omen -> omen.clock.timePicked()));

	public static final Setting<Integer> CUSTOM_TIME = TIME.add(
		Setting.of("custom_time", new WholeType(0, 23999), 6000)
			.name("Own time")
			.describe("For the locked time \"Own time\". 0 is sunrise, 6000 is noon, 12000 is sunset and 18000 is midnight.")
			.gameWide()
			.onChange(omen -> omen.clock.changed()));

	public static final Setting<LockedWeather> LOCKED_WEATHER = TIME.add(
		Setting.of("locked_weather", new ChoiceType<>(LockedWeather.class), LockedWeather.OFF)
			.name("Locked weather")
			.describe("Keeps the weather the same.")
			.gameWide()
			.onChange(omen -> omen.clock.changed()));

	// RUL-16

	public static final Setting<Cheats> CHEATS_MODE = CHEATS.add(
		Setting.of("cheats", new ChoiceType<>(Cheats.class), Cheats.NORMAL)
			.name("Cheats")
			.describe("Normal: as the world was made, and operators on a server. On: the host of a singleplayer world can use every command of Minecraft. Off: nobody in the game can use commands that need an operator, only the server console. Commands of Omen always follow their own permissions.")
			.gameWide()
			.onChange(omen -> omen.commandRules.cheatsChanged()));

	public static final Setting<List<String>> COMMANDS_OFF = CHEATS.add(
		Setting.of("commands_off", new ListType<>("command_list", CommandNameType.INSTANCE, MOST_ENTRIES, name -> name), List.<String>of())
			.name("Commands that are off")
			.describe("Players cannot use these, also not inside of /execute. Other names of the same command, such as tp for teleport, are off too. The server console, command blocks and data packs still can. /omen always works.")
			.onChange(omen -> omen.commandRules.listChanged()));

	private RuleSettings() {
	}

	private static Setting<Boolean> mechanic(String key, String name, String description) {
		return MECHANICS.add(Setting.of(key, BooleanType.INSTANCE, true)
			.name(name)
			.describe(description)
			.gameWide());
	}

	public static void registerFirst() {
		SettingRegistry.register(COMBAT);
		SettingRegistry.register(ITEMS);
		SettingRegistry.register(ENCHANTMENTS);
		SettingRegistry.register(WORLD);
	}

	public static void registerCommands() {
		SettingRegistry.register(COMMANDS);
	}
}
