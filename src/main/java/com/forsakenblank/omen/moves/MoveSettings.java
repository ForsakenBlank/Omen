package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.null_army.NullStyle;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** NUL-17: what every move has settings for. The values belong to one move, see {@link Move}. */
public final class MoveSettings {
	private static final int MOST_BOTS = 50;
	private static final int MOST_USES = 20;

	public static final SettingPage PAGE = SettingPage.saved("move", "Learned move");
	private static final SettingGroup WHO = PAGE.group("move_who", "Who uses it");
	private static final SettingGroup WHEN = PAGE.group("move_when", "When they use it");
	private static final SettingGroup HOW = PAGE.group("move_how", "How they play it");

	public static final Setting<Boolean> ON = WHO.add(
		Setting.of("on", BooleanType.INSTANCE, true)
			.name("Switched on")
			.describe("Off: nobody uses this move, and nothing about it is lost."));

	public static final Setting<List<MoveRank>> RANKS = WHO.add(
		Setting.of("ranks", new ListType<>("move_rank_list", new ChoiceType<>(MoveRank.class), MoveRank.values().length, rank -> rank), List.of(MoveRank.values()))
			.name("Ranks")
			.describe("Which null members can use it. They also need one of the styles below. With none here, only the single bots can."));

	public static final Setting<List<NullStyle>> STYLES = WHO.add(
		Setting.of("styles", new ListType<>("move_style_list", new ChoiceType<>(NullStyle.class), NullStyle.values().length, style -> style), List.of(NullStyle.values()))
			.name("Fighting styles")
			.describe("Which styles can use it. Commanders have the basic one, unless the Null settings say something else."));

	public static final Setting<List<String>> BOTS = WHO.add(
		Setting.of("bots", new ListType<>("bot_list", BotNameType.INSTANCE, MOST_BOTS, name -> name), List.<String>of())
			.name("Single bots")
			.describe("These can use it whatever their rank and style is. A name goes away when that null member leaves, because nobody has it again."));

	public static final Setting<Integer> GIVES = WHO.add(
		Setting.of("gives", new WholeType(0, MOST_USES), 0)
			.name("Items for this many uses")
			.describe("Everyone who can use it gets the items for it, the same ones that were used in the recording. 0: only those use it who have them anyway. Those who are here already get what they do not have when this changes."));

	public static final Setting<Integer> CHANCE = WHEN.add(
		Setting.of("chance", new WholeType(1, 100), 40)
			.name("How often")
			.describe("In how many of 100 cases they use it when it would fit. They think about it at most once every 2 seconds, and those who are not good with items do it less often."));

	public static final Setting<Long> PAUSE = WHEN.add(
		Setting.of("pause", new DurationType(0, TimeUnit.MINUTES.toMillis(10)), TimeUnit.SECONDS.toMillis(15))
			.name("Time between two uses")
			.describe("How long the same bot waits until it uses this move again."));

	public static final Setting<Double> DISTANCE_OFF = WHEN.add(
		Setting.of("distance_off", new DecimalType(0.5, 32), 3.0)
			.name("Other distance")
			.describe("How many blocks closer or further away than in the recording the target can be when it starts."));

	public static final Setting<Double> HEIGHT_OFF = WHEN.add(
		Setting.of("height_off", new DecimalType(0.5, 32), 2.0)
			.name("Other height")
			.describe("How many blocks higher or lower than in the recording a bot can be when it starts, seen from its target."));

	public static final Setting<Integer> HEALTH = WHEN.add(
		Setting.of("health", new WholeType(0, 100), 30)
			.name("Least health")
			.describe("Nobody starts it with less than this many percent of their health."));

	public static final Setting<Boolean> MIRRORS = HOW.add(
		Setting.of("mirrors", BooleanType.INSTANCE, true)
			.name("Can be mirrored")
			.describe("They can also play it with left and right the other way around, for example when there is more room on the other side."));

	public static final Setting<Long> CUT_START = HOW.add(
		Setting.of("cut_start", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), 0L)
			.name("Leave out at the start")
			.describe("This much of the recording is not played, such as 500ms or 2s. Nothing of it is lost."));

	public static final Setting<Long> CUT_END = HOW.add(
		Setting.of("cut_end", new DurationType(0, TimeUnit.MINUTES.toMillis(1)), 0L)
			.name("Leave out at the end")
			.describe("The same for the end of the recording."));

	private MoveSettings() {
	}
}
