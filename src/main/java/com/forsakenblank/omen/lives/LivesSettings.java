package com.forsakenblank.omen.lives;

import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.WholeType;

import java.util.concurrent.TimeUnit;

/** The settings of lives, on the page "Lives and health". */
public final class LivesSettings {
	public static final int MOST_LIVES = 1000;
	private static final SettingGroup LIVES = ServerSettings.LIVES_PAGE.group("lives_rules", "Lives");
	private static final SettingGroup COLOURS = ServerSettings.LIVES_PAGE.group("life_colours", "Life colours");

	public static final Setting<Boolean> ENABLED = LIVES.add(
		Setting.of("lives_enabled", BooleanType.INSTANCE, true)
			.name("Lives")
			.describe("Every player has a number of lives and loses one when they die. Off switches all of it off.")
			.gameWide()
			.onChange(omen -> omen.lives.settingsChanged()));

	/** RUL-01. Someone who never gained or lost a life has this many. */
	public static final Setting<Integer> STARTING = LIVES.add(
		Setting.of("starting_lives", new WholeType(1, MOST_LIVES), 3)
			.name("Lives per player")
			.describe("How many lives players start with. Players who never lost or got a life follow this.")
			.onChange(omen -> omen.lives.settingsChanged()));

	public static final Setting<Boolean> GIFTING = LIVES.add(
		Setting.of("gifting", BooleanType.INSTANCE, true)
			.name("Gifting lives")
			.describe("Players can give a life to another player with /gift.")
			.gameWide());

	public static final Setting<Boolean> GIFT_LAST = LIVES.add(
		Setting.of("gift_last_life", BooleanType.INSTANCE, false)
			.name("Allow giving the last life")
			.describe("A player with one life left can give it away, and is then out of lives.")
			.gameWide());

	public static final Setting<OutRule> OUT_RULE = LIVES.add(
		Setting.of("out_rule", new ChoiceType<>(OutRule.class), OutRule.SPECTATOR)
			.name("Out of lives")
			.describe("What happens at zero lives. The owner and the host of a singleplayer world become spectator instead of being kicked or banned.")
			.onChange(omen -> omen.lives.settingsChanged()));

	public static final Setting<Long> BAN_TIME = LIVES.add(
		Setting.of("ban_time", new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(365)), TimeUnit.HOURS.toMillis(1))
			.name("Ban time")
			.describe("How long the temporary ban lasts."));

	public static final Setting<Integer> AFTER_BAN = LIVES.add(
		Setting.of("lives_after_ban", new WholeType(1, MOST_LIVES), 1)
			.name("Lives after a ban")
			.describe("How many lives someone has when their ban is over."));

	public static final Setting<Boolean> GHOST_INVISIBLE = LIVES.add(
		Setting.of("ghost_invisible", BooleanType.INSTANCE, true)
			.name("Ghosts are invisible")
			.describe("Ghosts can be heard but not seen.")
			.onChange(omen -> omen.lives.settingsChanged()));

	public static final Setting<Boolean> COLOURS_ON = COLOURS.add(
		Setting.of("life_colours", BooleanType.INSTANCE, true)
			.name("Colour names by lives")
			.describe("Colours names in chat, above heads and in the player list by how many lives are left.")
			.gameWide()
			.onChange(omen -> omen.lives.coloursChanged()));

	public static final Setting<LifeColour> COLOUR_MANY = colour("colour_many", "3 or more lives", LifeColour.GREEN);
	public static final Setting<LifeColour> COLOUR_TWO = colour("colour_two", "2 lives", LifeColour.YELLOW);
	public static final Setting<LifeColour> COLOUR_ONE = colour("colour_one", "1 life", LifeColour.RED);
	public static final Setting<LifeColour> COLOUR_NONE = colour("colour_none", "No lives", LifeColour.GRAY);

	private LivesSettings() {
	}

	private static Setting<LifeColour> colour(String key, String name, LifeColour normal) {
		return COLOURS.add(
			Setting.of(key, new ChoiceType<>(LifeColour.class), normal)
				.name(name)
				.describe("The name colour for this number of lives.")
				.gameWide()
				.onChange(omen -> omen.lives.coloursChanged()));
	}

	/** Makes sure the settings exist when the page is registered. */
	public static void register() {
	}
}
