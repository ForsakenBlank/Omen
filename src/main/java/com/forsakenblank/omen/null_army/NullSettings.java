package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.bot.brain.SkillLevel;
import com.forsakenblank.omen.identity.PlayerNameType;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

/** NUL-01 to NUL-04: everything about null members apart from what they wear, which is in {@link NullGear}. */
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

	public static final Rank SOLDIERS = new Rank(NullRank.SOLDIER, PAGE.group("null_soldiers", "Soldiers"), SkillLevel.NORMAL, 4, 0, 4, 0);
	private static final SettingGroup COMMANDER_GROUP = PAGE.group("null_commanders", "Commanders");
	public static final Rank COMMANDERS = new Rank(NullRank.COMMANDER, COMMANDER_GROUP, SkillLevel.EXTREME, 8, 2, 16, 1);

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

	/** The settings that both ranks have. */
	public static final class Rank {
		public final Setting<SkillLevel> skill;
		public final Setting<Integer> apples;
		public final Setting<Integer> greatApples;
		public final Setting<Integer> pearls;
		public final Setting<Integer> totems;

		private Rank(NullRank rank, SettingGroup group, SkillLevel skill, int apples, int greatApples, int pearls, int totems) {
			this.skill = group.add(Setting.of(rank.id() + "_skill", new ChoiceType<>(SkillLevel.class), skill)
				.name("How good they are")
				.describe("Decides how fast they react, how well they aim, how often they hit, how often a critical hit works, and how well they use items. "
					+ (rank == NullRank.COMMANDER ? "Commanders know more than soldiers at every level." : "Counts at once, also for those who are here."))
				.gameWide());
			this.apples = count(group, rank, "apples", "Golden apples", MOST_ITEMS, apples);
			this.greatApples = count(group, rank, "enchanted_apples", "Enchanted golden apples", MOST_ITEMS, greatApples);
			this.pearls = count(group, rank, "pearls", "Ender pearls", MOST_ITEMS, pearls);
			this.totems = count(group, rank, "totems", "Totems", MOST_TOTEMS, totems);
		}

		private static Setting<Integer> count(SettingGroup group, NullRank rank, String key, String name, int most, int value) {
			return group.add(Setting.of(rank.id() + "_" + key, new WholeType(0, most), value)
				.name(name)
				.describe("How many each of them has. Used up means gone until the next call.")
				.gameWide());
		}
	}

	private NullSettings() {
	}

	static Rank of(NullRank rank) {
		return rank == NullRank.COMMANDER ? COMMANDERS : SOLDIERS;
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
