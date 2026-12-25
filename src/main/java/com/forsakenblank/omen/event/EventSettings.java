package com.forsakenblank.omen.event;

import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.TextType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

/** The settings of teams, arenas and everything else for events. */
public final class EventSettings {
	public static final SettingPage PAGE = SettingPage.server("events", "Events");
	/** Minecraft shows at most 15 lines in the sidebar, and the time takes two of them. */
	private static final int MOST_LINES = 13;
	private static final int TEXT_LENGTH = 60;
	private static final SettingGroup TEAMS = PAGE.group("teams", "Teams");
	private static final SettingGroup ARENAS = PAGE.group("arenas", "Arenas");
	private static final SettingGroup TITLES = PAGE.group("titles", "Titles and countdowns");
	private static final SettingGroup BOARD = PAGE.group("board", "Scoreboard and timer");
	private static final SettingGroup DRAW = PAGE.group("draw", "Role draw");
	private static final SettingGroup POLLS = PAGE.group("polls", "Polls");

	// EVT-01

	public static final Setting<Boolean> TEAM_TAGS = TEAMS.add(
		Setting.of("team_tags", BooleanType.INSTANCE, true)
			.name("Team before names")
			.describe("Shows the team of a player in its colour before their name, in chat, above heads and in the player list.")
			.gameWide()
			.onChange(omen -> omen.lives.coloursChanged()));

	public static final Setting<Boolean> TEAM_COLOURS = TEAMS.add(
		Setting.of("team_colours", BooleanType.INSTANCE, false)
			.name("Team colour instead of life colour")
			.describe("Names have the colour of the team. Off keeps the colour for the lives that are left, as long as those are on.")
			.gameWide()
			.onChange(omen -> omen.lives.coloursChanged()));

	// EVT-02 and EVT-03

	public static final Setting<Boolean> ARENA_FREE = ARENAS.add(
		Setting.of("arena_free", BooleanType.INSTANCE, false)
			.name("Free from arena rules")
			.describe("Set this for a host or a role that has to build and walk in and out of arenas. Off for everyone, admins too.")
			.onChange(omen -> omen.arenas.rulesChanged()));

	public static final Setting<Integer> ARENA_SPEED = ARENAS.add(
		Setting.of("arena_speed", new WholeType(100, 50000), 4000)
			.name("Reset speed")
			.describe("How many blocks an arena reset changes in one tick at most. It also slows down by itself when the server is busy.")
			.gameWide());

	// EVT-04

	public static final Setting<Long> TITLE_TIME = TITLES.add(
		Setting.of("title_time", new DurationType(500, TimeUnit.MINUTES.toMillis(1)), TimeUnit.SECONDS.toMillis(5))
			.name("How long titles stay")
			.describe("Without the time it takes to fade in and out.")
			.gameWide());

	public static final Setting<LifeColour> TITLE_COLOUR = TITLES.add(
		Setting.of("title_colour", new ChoiceType<>(LifeColour.class), LifeColour.GOLD)
			.name("Title colour")
			.describe("The colour of big titles and of the text on boss bars.")
			.gameWide());

	public static final Setting<EventSound> TITLE_SOUND = TITLES.add(
		Setting.of("title_sound", new ChoiceType<>(EventSound.class), EventSound.LEVEL_UP)
			.name("Title sound")
			.describe("What everyone who gets a title hears.")
			.gameWide());

	public static final Setting<Integer> COUNT_FROM = TITLES.add(
		Setting.of("count_from", new WholeType(0, 60), 5)
			.name("Big numbers for the last seconds")
			.describe("A countdown shows this many seconds at the end as a big number with a sound. 0 is none.")
			.gameWide());

	public static final Setting<EventSound> COUNT_SOUND = TITLES.add(
		Setting.of("count_sound", new ChoiceType<>(EventSound.class), EventSound.PLING)
			.name("Sound of the numbers")
			.describe("Heard with every big number.")
			.gameWide());

	public static final Setting<Boolean> COUNT_BAR = TITLES.add(
		Setting.of("count_bar", BooleanType.INSTANCE, true)
			.name("Boss bar during a countdown")
			.describe("Shows the time that is left at the top of the screen.")
			.gameWide());

	public static final Setting<String> COUNT_END = TITLES.add(
		Setting.of("count_end", new TextType(TEXT_LENGTH), "Go!")
			.name("Text at the end of a countdown")
			.describe("Shown big when the time is over.")
			.gameWide());

	public static final Setting<EventSound> COUNT_END_SOUND = TITLES.add(
		Setting.of("count_end_sound", new ChoiceType<>(EventSound.class), EventSound.HORN)
			.name("Sound at the end of a countdown")
			.describe("Heard when the time is over.")
			.gameWide());

	// EVT-05

	public static final Setting<String> BOARD_TITLE = BOARD.add(
		Setting.of("board_title", new TextType(TEXT_LENGTH), "Event")
			.name("Title of the sidebar")
			.describe("Shown above the list.")
			.gameWide()
			.onChange(omen -> omen.board.changed()));

	public static final Setting<BoardList> BOARD_LISTS = BOARD.add(
		Setting.of("board_lists", new ChoiceType<>(BoardList.class), BoardList.PLAYERS)
			.name("What it lists")
			.describe("Every player, or every team with the points of all of its players together.")
			.gameWide()
			.onChange(omen -> omen.board.changed()));

	public static final Setting<Boolean> BOARD_POINTS = BOARD.add(
		Setting.of("board_points", BooleanType.INSTANCE, true)
			.name("Show points")
			.describe("The places are by points either way.")
			.gameWide()
			.onChange(omen -> omen.board.changed()));

	public static final Setting<Boolean> BOARD_LIVES = BOARD.add(
		Setting.of("board_lives", BooleanType.INSTANCE, true)
			.name("Show lives")
			.describe("How many lives each one has left. Only when lives are switched on.")
			.gameWide()
			.onChange(omen -> omen.board.changed()));

	public static final Setting<Integer> BOARD_LINES = BOARD.add(
		Setting.of("board_lines", new WholeType(1, MOST_LINES), 10)
			.name("Places to show")
			.describe("Someone who is further down sees their own place as the last one.")
			.gameWide()
			.onChange(omen -> omen.board.changed()));

	public static final Setting<Boolean> BOARD_SHOWN = BOARD.add(
		Setting.of("board_shown", BooleanType.INSTANCE, true)
			.name("Sees the sidebar")
			.describe("Off hides the sidebar for a player or role.")
			.onChange(omen -> omen.board.changed()));

	public static final Setting<String> TIMER_END = BOARD.add(
		Setting.of("timer_end", new TextType(TEXT_LENGTH), "Time is up")
			.name("Text when the timer ends")
			.describe("Shown big to everyone.")
			.gameWide());

	// EVT-06

	public static final Setting<Boolean> DRAW_HOST = DRAW.add(
		Setting.of("draw_host", BooleanType.INSTANCE, true)
			.name("The host can get a role")
			.describe("Off leaves out whoever starts the draw.")
			.gameWide());

	// EVT-08

	public static final Setting<Boolean> POLL_LIVE = POLLS.add(
		Setting.of("poll_live", BooleanType.INSTANCE, true)
			.name("Results while a poll is open")
			.describe("Off keeps the votes secret until the poll ends. Whoever may start polls always sees them.")
			.gameWide()
			.onChange(omen -> omen.views.changed()));

	public static final Setting<Boolean> POLL_BAR = POLLS.add(
		Setting.of("poll_bar", BooleanType.INSTANCE, true)
			.name("Boss bar for open polls")
			.describe("Shows the question at the top of the screen, with the votes when those are not secret.")
			.gameWide());

	private EventSettings() {
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
