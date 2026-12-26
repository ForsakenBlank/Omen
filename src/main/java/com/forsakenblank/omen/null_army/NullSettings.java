package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.SkillLevel;
import com.forsakenblank.omen.identity.PlayerNameType;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * NUL-01 to NUL-10: everything about null members apart from what they wear, which is in {@link NullGear}. What belongs to one
 * fighting style is in {@link NullStyleSettings}, and the boss in {@link NullBossSettings}.
 */
public final class NullSettings {
	/** More than this cannot be set. */
	public static final int MOST = 200;
	private static final int MOST_ITEMS = 64;
	private static final int MOST_TOTEMS = 16;

	public static final SettingPage PAGE = SettingPage.server("null", "Null");
	private static final SettingGroup MEMBERS = PAGE.group("null_members", "All null members");

	public static final Setting<Integer> MOST_AT_ONCE = MEMBERS.add(
		Setting.of("most", new WholeType(1, MOST), 50)
			.name("Most at once")
			.describe("How many null members can be on the server at the same time. Every one of them is as much work for the server as a player, and a bit more while it fights. So many of them make a slow server slower.")
			.gameWide());

	public static final Setting<Integer> SOLDIERS_PER_COMMANDER = MEMBERS.add(
		Setting.of("soldiers_per_commander", new WholeType(0, MOST), 10)
			.name("Soldiers for each commander")
			.describe("One commander comes along for this many soldiers, when nobody says how many. 0 is no commanders.")
			.gameWide());

	public static final Setting<String> SKIN_ACCOUNT = MEMBERS.add(
		Setting.of("skin_account", PlayerNameType.INSTANCE, "")
			.name("Account with a black skin")
			.describe("Only for players without Omen. Minecraft shows them no other skins than those of real accounts, so this has to be the name of an account with a completely black skin. Empty: they see one of the normal skins. Players with Omen always see the black skin.")
			.gameWide()
			.onChange(omen -> omen.army.skinChanged()));

	public static final Setting<Boolean> ARRIVALS = MEMBERS.add(
		Setting.of("arrivals", BooleanType.INSTANCE, true)
			.name("Join and leave messages")
			.describe("Null members join and leave with a message like players do. More than 5 at once are only one message.")
			.gameWide());

	public static final Setting<Boolean> LISTED = MEMBERS.add(
		Setting.of("listed", BooleanType.INSTANCE, false)
			.name("Shown in the player list")
			.describe("If null members are in the list that players see with the Tab key.")
			.gameWide()
			.onChange(omen -> omen.identity.changed()));

	public static final Setting<Boolean> BLACK_SHIELDS = MEMBERS.add(
		Setting.of("black_shields", BooleanType.INSTANCE, true)
			.name("Black shields with a white dot")
			.describe("Every shield of a null member is black with a white dot in the middle. Everyone sees that, also without Omen. Off: shields look like they are saved in the gear.")
			.gameWide()
			.onChange(omen -> omen.army.shieldsChanged()));

	private static final Pack SOLDIERS = new Pack(NullKit.SOLDIER, PAGE.group("null_soldiers", "Soldiers"), SkillLevel.NORMAL, 4, 0, 4, 0);
	private static final SettingGroup COMMANDER_GROUP = PAGE.group("null_commanders", "Commanders");
	private static final Pack COMMANDERS = new Pack(NullKit.COMMANDER, COMMANDER_GROUP, SkillLevel.EXTREME, 0, 4, 16, 1);

	public static final Setting<NullStyle> COMMANDER_STYLE = COMMANDER_GROUP.add(
		Setting.of("commander_style", new ChoiceType<>(NullStyle.class), NullStyle.BASIC)
			.name("Fighting style")
			.describe("Commanders can fight like divers, archers, healers or cart users on top of everything that they know already. They keep their own gear, and get the rockets, arrows, potions or carts of that style. Counts for new ones.")
			.gameWide());

	public static final Setting<Boolean> STASIS = COMMANDER_GROUP.add(
		Setting.of("stasis", BooleanType.INSTANCE, true)
			.name("Stasis")
			.describe("When the totem of a commander pops, it vanishes with an ender pearl, and comes back healed later.")
			.gameWide());

	public static final Setting<Long> STASIS_TIME = COMMANDER_GROUP.add(
		Setting.of("stasis_time", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(10))
			.name("Stasis time")
			.describe("How long it takes until a commander comes back.")
			.gameWide());

	public static final Setting<Integer> STASIS_USES = COMMANDER_GROUP.add(
		Setting.of("stasis_uses", new WholeType(1, 100), 1)
			.name("Stasis uses")
			.describe("How often one commander can do this until it is called again.")
			.gameWide());

	private static final SettingGroup MOVES = PAGE.group("null_moves", "Learned moves");
	private static final SettingGroup ORDERS = PAGE.group("null_orders", "Orders");
	private static final SettingGroup DEATH = PAGE.group("null_death", "Dying and leaving");
	private static final SettingGroup TOTEM = PAGE.group("null_totem", "Totem of Null");
	private static final SettingGroup RAID = PAGE.group("null_raid", "Raids");

	public static final Setting<Boolean> USE_MOVES = MOVES.add(
		Setting.of("use_moves", BooleanType.INSTANCE, true)
			.name("Use learned moves")
			.describe("Null members use the moves on the page Learned moves in a fight. Off: none of them does, whatever is set there.")
			.gameWide());

	public static final Setting<Long> LONGEST_MOVE = MOVES.add(
		Setting.of("longest_move", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(20))
			.name("Longest recording")
			.describe("The recording of a move ends by itself after this, and is saved.")
			.gameWide());

	public static final Setting<Integer> EVERYONE_RANGE = ORDERS.add(
		Setting.of("everyone_range", new WholeType(4, 48), 32)
			.name("Range of Attack everyone near")
			.describe("How many blocks around their leader null members look for players and hostile mobs with this order. The order itself needs a permission of its own.")
			.gameWide());

	public static final Setting<Integer> LEAVE_SHARE = ORDERS.add(
		Setting.of("leave_share", new WholeType(1, MOST), 1)
			.name("Null members for each portal")
			.describe("How many of them share a portal when they leave through portals. With 1 everyone makes their own. There are never more than 30 portals at once, and then they share.")
			.gameWide());

	public static final Setting<Long> LEAVE_TIME = ORDERS.add(
		Setting.of("leave_time", new DurationType(TimeUnit.SECONDS.toMillis(3), TimeUnit.MINUTES.toMillis(2)), TimeUnit.SECONDS.toMillis(15))
			.name("Time to get to a portal")
			.describe("Whoever is not in a portal after this leaves in smoke instead.")
			.gameWide());

	public static final Setting<Boolean> KICKED = DEATH.add(
		Setting.of("kicked", BooleanType.INSTANCE, true)
			.name("Kicked when they die")
			.describe("On: whoever dies leaves the game and does not come back. Off: they come back next to their leader, until their time is over or they are sent away. In a raid they never come back.")
			.gameWide());

	public static final Setting<Long> RESPAWN_TIME = DEATH.add(
		Setting.of("respawn_time", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(10))
			.name("Time until they come back")
			.describe("How long it takes after they died. Only counts when they are not kicked.")
			.gameWide());

	public static final Setting<Boolean> DEATH_MESSAGES = DEATH.add(
		Setting.of("death_messages", BooleanType.INSTANCE, true)
			.name("Death messages")
			.describe("Null members die with a message like players do.")
			.gameWide());

	public static final Setting<Long> LEADER_GONE = DEATH.add(
		Setting.of("leader_gone", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(30))
			.name("Leave without their leader")
			.describe("How long after their leader left the game they leave too, unless someone else has the Totem of Null.")
			.gameWide());

	public static final Setting<Long> TOTEM_DELAY = TOTEM.add(
		Setting.of("totem_delay", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(3))
			.name("Time until they die")
			.describe("When the Totem of Null pops, or its carrier dies with it, every null member stands still for this long, and then all of them die at once.")
			.gameWide());

	public static final Setting<Boolean> TOTEM_LEADS = TOTEM.add(
		Setting.of("totem_leads", BooleanType.INSTANCE, true)
			.name("Leads every null member")
			.describe("Whoever carries the Totem of Null leads all of them, whoever called them. Off: they always obey whoever called them.")
			.gameWide());

	public static final Setting<Boolean> CALL_NEEDS_TOTEM = TOTEM.add(
		Setting.of("call_needs_totem", BooleanType.INSTANCE, false)
			.name("Calling needs the totem")
			.describe("Null horns and rods only work for whoever carries the Totem of Null.")
			.gameWide());

	public static final Setting<Boolean> TOTEM_SAVES = TOTEM.add(
		Setting.of("totem_saves", BooleanType.INSTANCE, true)
			.name("Saves its carrier")
			.describe("It pops like a normal totem when it is in a hand, and saves its carrier once. Off: it never pops, and only goes when its carrier dies.")
			.gameWide()
			.onChange(omen -> omen.items.saved.kindChanged(ItemKinds.TOTEM_OF_NULL)));

	public static final Setting<Integer> RAID_WAVES = RAID.add(
		Setting.of("raid_waves", new WholeType(1, 50), 3)
			.name("Waves")
			.describe("How many waves a raid has, when nobody says something else at the start.")
			.gameWide());

	public static final Setting<Integer> RAID_SOLDIERS = RAID.add(
		Setting.of("raid_soldiers", new WholeType(0, MOST), 10)
			.name("Soldiers in each wave")
			.describe("The basic ones. Only as many come as there is room for under the most at once.")
			.gameWide());

	public static final Setting<Integer> RAID_COMMANDERS = RAID.add(
		Setting.of("raid_commanders", new WholeType(0, MOST), 1)
			.name("Commanders in each wave")
			.describe("How many commanders come with every wave.")
			.gameWide());

	/** By style, without the basic one. */
	public static final Map<NullStyle, Setting<Integer>> RAID_STYLES = NullStyleSettings.counts(RAID, "raid_", false);

	public static final Setting<Boolean> RAID_BOSS = RAID.add(
		Setting.of("raid_boss", BooleanType.INSTANCE, false)
			.name("Boss in the last wave")
			.describe("The commander from the boss page comes with the last wave, with all of its phases and its reward.")
			.gameWide());

	public static final Setting<Long> RAID_PAUSE = RAID.add(
		Setting.of("raid_pause", new DurationType(0, TimeUnit.HOURS.toMillis(1)), TimeUnit.SECONDS.toMillis(20))
			.name("Time between waves")
			.describe("How long it takes after a wave is beaten until the next one comes.")
			.gameWide());

	public static final Setting<NullArrival> RAID_ARRIVAL = RAID.add(
		Setting.of("raid_arrival", new ChoiceType<>(NullArrival.class), NullArrival.SMOKE)
			.name("How they come")
			.describe("Out of dark smoke around their target, or with ender pearls from the sky. Under a roof it is always smoke.")
			.gameWide());

	public static final Setting<Boolean> RAID_TOTEM = RAID.add(
		Setting.of("raid_totem", BooleanType.INSTANCE, false)
			.name("Totem of Null takes over raids")
			.describe("Off: nobody leads the null members of a raid, and the Totem of Null does nothing to them. On: whoever carries it takes them over.")
			.gameWide());

	/** The settings that every kind of null member has. */
	public static final class Pack {
		public final Setting<SkillLevel> skill;
		public final Setting<Integer> apples;
		public final Setting<Integer> greatApples;
		public final Setting<Integer> pearls;
		public final Setting<Integer> totems;

		Pack(NullKit kit, SettingGroup group, SkillLevel skill, int apples, int greatApples, int pearls, int totems) {
			this.skill = group.add(Setting.of(kit.id() + "_skill", new ChoiceType<>(SkillLevel.class), skill)
				.name(kit == NullKit.BOSS ? "How good it is" : "How good they are")
				.describe("Decides how fast they react, how well they aim, how often they hit, how often a critical hit works, and how well they use items. "
					+ (kit.anyStyle() ? "Commanders know more than soldiers at every level." : "Counts at once, also for those who are here."))
				.gameWide());
			this.apples = count(group, kit, "apples", "Golden apples", MOST_ITEMS, apples);
			this.greatApples = count(group, kit, "enchanted_apples", "Enchanted golden apples", MOST_ITEMS, greatApples);
			this.pearls = count(group, kit, "pearls", "Ender pearls", MOST_ITEMS, pearls);
			this.totems = count(group, kit, "totems", "Totems", MOST_TOTEMS, totems);
		}
	}

	/** How many of an item someone has from the start. */
	static Setting<Integer> count(SettingGroup group, NullKit kit, String key, String name, int most, int value) {
		return group.add(Setting.of(kit.id() + "_" + key, new WholeType(0, most), value)
			.name(name)
			.describe(kit == NullKit.BOSS ? "How many it has at the start of every phase." : "How many each of them has. Used up means gone until the next call.")
			.gameWide());
	}

	private NullSettings() {
	}

	public static Pack of(NullKit kit) {
		return switch (kit) {
			case SOLDIER -> SOLDIERS;
			case COMMANDER -> COMMANDERS;
			case BOSS -> NullBossSettings.PACK;
			default -> NullStyleSettings.pack(kit);
		};
	}

	public static void register() {
		SettingRegistry.register(PAGE);
		NullStyleSettings.register();
		NullBossSettings.register();
	}
}
