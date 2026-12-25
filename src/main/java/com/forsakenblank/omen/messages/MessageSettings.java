package com.forsakenblank.omen.messages;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.TextType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.List;
import java.util.Locale;

/** RUL-12 and RUL-17, on the page "Chat and messages". */
public final class MessageSettings {
	private static final int TEXT_LENGTH = 200;
	private static final int ROLE_LENGTH = 40;
	private static final int MOST_ROLES = 32;
	private static final int MOST_CHUNKS = 1000;

	public static final SettingPage PAGE = SettingPage.server("messages", "Chat and messages");
	private static final SettingGroup DEATHS = PAGE.group("death_messages", "Death messages");
	private static final SettingGroup JOINS = PAGE.group("join_messages", "Join and leave messages");
	private static final SettingGroup ADVANCEMENTS = PAGE.group("advancement_messages", "Advancements");
	private static final SettingGroup DISTANCE = PAGE.group("message_distance", "Message distance");

	public static final Setting<MessageMode> DEATH_MODE = DEATHS.add(
		Setting.of("death_mode", new ChoiceType<>(MessageMode.class), MessageMode.SHOWN)
			.name("Death messages")
			.describe("Shown, hidden, replaced by your own text, or with random letters instead of names. Can differ per role and player who dies."));

	public static final Setting<String> DEATH_TEXT = DEATHS.add(
		Setting.of("death_text", new TextType(TEXT_LENGTH), "{player} died")
			.name("Own death text")
			.describe("Used with Own text. {player} is who died and {killer} who did it, or \"something\"."));

	public static final Setting<MessageMode> JOIN_MODE = JOINS.add(
		Setting.of("join_mode", new ChoiceType<>(MessageMode.class), MessageMode.SHOWN)
			.name("Join and leave messages")
			.describe("Shown, hidden, replaced by your own text, or with random letters instead of names. Can differ per role and player."));

	public static final Setting<String> JOIN_TEXT = JOINS.add(
		Setting.of("join_text", new TextType(TEXT_LENGTH), "{player} joined")
			.name("Own join text")
			.describe("Used with Own text. {player} is who joined."));

	public static final Setting<String> LEAVE_TEXT = JOINS.add(
		Setting.of("leave_text", new TextType(TEXT_LENGTH), "{player} left")
			.name("Own leave text")
			.describe("Used with Own text. {player} is who left."));

	public static final Setting<Boolean> HIDE_ADVANCEMENTS = ADVANCEMENTS.add(
		Setting.of("hide_advancements", BooleanType.INSTANCE, false)
			.name("Hide advancement messages")
			.describe("Nobody hears about advancements of this player."));

	/** 0 is no limit. */
	public static final Setting<Integer> CHAT_RANGE = DISTANCE.add(
		Setting.of("message_range", new WholeType(0, MOST_CHUNKS), 0)
			.name("Message range in chunks")
			.describe("Chat and death messages only reach players this close. 0 is off, then everyone gets everything.")
			.gameWide());

	/** 0 is nothing. */
	public static final Setting<Integer> FAR_RANGE = DISTANCE.add(
		Setting.of("far_range", new WholeType(0, MOST_CHUNKS), 0)
			.name("Far range in chunks")
			.describe("Players further than the message range, but this close, get a short text instead. 0 is nothing.")
			.gameWide());

	public static final Setting<String> FAR_DEATH_TEXT = DISTANCE.add(
		Setting.of("far_death_text", new TextType(TEXT_LENGTH), "Someone was killed nearby.")
			.name("Far death text")
			.describe("What players in the far range get for a death. It never says who.")
			.gameWide());

	public static final Setting<String> FAR_CHAT_TEXT = DISTANCE.add(
		Setting.of("far_chat_text", new TextType(TEXT_LENGTH), "You hear someone talking nearby.")
			.name("Far chat text")
			.describe("What players in the far range get for a chat message. It never says who.")
			.gameWide());

	public static final Setting<List<String>> HEAR_ALL = DISTANCE.add(
		Setting.of("hear_all", new ListType<>("role_list", new TextType(ROLE_LENGTH), MOST_ROLES, role -> role.toLowerCase(Locale.ROOT)), List.of())
			.name("Roles that hear everything")
			.describe("Role IDs, such as admin. Their members get every message, at any distance and from players without lives.")
			.gameWide());

	private MessageSettings() {
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
