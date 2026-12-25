package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.ServerSettings;
import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.TextType;

import java.util.List;
import java.util.Locale;

/** SPC-03, on the page "Lives and health". Every value is the one of the player without lives, so it can differ per role. */
public final class DeadSettings {
	private static final int ROLE_LENGTH = 40;
	private static final int MOST_ROLES = 32;
	private static final SettingGroup GROUP = ServerSettings.LIVES_PAGE.group("dead_players", "Players without lives");

	public static final Setting<Boolean> CHAT_APART = GROUP.add(
		Setting.of("dead_chat_apart", BooleanType.INSTANCE, false)
			.name("Keep their chat from living players")
			.describe("Chat and private messages of players without lives only reach others without lives, and \"Roles that hear everything\"."));

	public static final Setting<WatchRule> WATCH_RULE = GROUP.add(
		Setting.of("dead_watch_rule", new ChoiceType<>(WatchRule.class), WatchRule.ANYONE)
			.name("Who they can watch")
			.describe("Who players without lives can watch with /spectate. When this is not Anyone, switch off flying around too, or they can still fly to everyone.")
			.onChange(omen -> omen.views.changed()));

	public static final Setting<List<String>> WATCH_ROLES = GROUP.add(
		Setting.of("dead_watch_roles", new ListType<>("role_list", new TextType(ROLE_LENGTH), MOST_ROLES, role -> role.toLowerCase(Locale.ROOT)), List.of())
			.name("Roles they can watch")
			.describe("Role IDs. Used with \"Players with chosen roles\".")
			.onChange(omen -> omen.views.changed()));

	public static final Setting<Boolean> FLY_AROUND = GROUP.add(
		Setting.of("dead_fly_around", BooleanType.INSTANCE, true)
			.name("Spectators can fly around")
			.describe("Off keeps spectators without lives in their place, so they only see who they are allowed to watch."));

	private DeadSettings() {
	}

	/** Makes sure the settings exist when the page is registered. */
	public static void register() {
	}
}
