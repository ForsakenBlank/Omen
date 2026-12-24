package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

/** The settings for name tags, the player list, and names and skins. All of them can differ per role and player. */
public final class NameSettings {
	/** What everyone is called when the list is anonymous. */
	public static final String ANONYMOUS_NAME = "Anonymous";
	public static final SettingPage PAGE = SettingPage.server("names", "Names and tab list");
	private static final SettingGroup EVERYONE = PAGE.group("names_everyone", "Name tags and player list");
	private static final SettingGroup PERSON = PAGE.group("names_person", "Name and skin");

	public static final Setting<Boolean> HIDE_NAME_TAGS = EVERYONE.add(
		Setting.of("hide_name_tags", BooleanType.INSTANCE, false)
			.name("Hide name tags")
			.describe("Nobody sees a name above the heads of players.")
			.onChange(omen -> omen.identity.changed()));

	public static final Setting<Boolean> ANONYMOUS_LIST = EVERYONE.add(
		Setting.of("anonymous_list", BooleanType.INSTANCE, false)
			.name("Anonymous player list")
			.describe("The player list shows how many players there are, but not who they are.")
			.onChange(omen -> omen.identity.changed()));

	public static final Setting<Boolean> OFF_LIST = EVERYONE.add(
		Setting.of("off_list", BooleanType.INSTANCE, false)
			.name("Leave off the player list")
			.describe("Leaves players out of the player list. Meant for one role or player. They can still be seen in the world and in chat.")
			.onChange(omen -> omen.identity.changed()));

	public static final Setting<Boolean> HIDE_COORDINATES = EVERYONE.add(
		Setting.of("hide_coordinates", BooleanType.INSTANCE, false)
			.name("Hide coordinates")
			.describe("Players do not see coordinates and other details on their debug screen.")
			.onChange(omen -> omen.identity.changed()));

	/** Empty is the real name. */
	public static final Setting<String> SHOWN_NAME = PERSON.add(
		Setting.of("shown_name", ShownNameType.INSTANCE, "")
			.name("Shown name")
			.describe("What a player is called everywhere, instead of their own name. Meant for one role or player.")
			.onChange(omen -> omen.identity.changed()));

	/** The name of the player whose skin it is. Empty is their own skin. */
	public static final Setting<String> SHOWN_SKIN = PERSON.add(
		Setting.of("shown_skin", PlayerNameType.INSTANCE, "")
			.name("Shown skin")
			.describe("The name of the player whose skin is shown instead of their own. Meant for one role or player.")
			.onChange(omen -> omen.identity.changed()));

	private NameSettings() {
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
