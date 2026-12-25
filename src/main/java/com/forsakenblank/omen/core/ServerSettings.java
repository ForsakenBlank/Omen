package com.forsakenblank.omen.core;

import com.forsakenblank.omen.event.EventSettings;
import com.forsakenblank.omen.features.enderchest.EnderChestSize;
import com.forsakenblank.omen.features.hearts.MaxHearts;
import com.forsakenblank.omen.features.spectate.DeadSettings;
import com.forsakenblank.omen.identity.NameSettings;
import com.forsakenblank.omen.lives.LivesSettings;
import com.forsakenblank.omen.messages.MessageSettings;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.TemporarySettings;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.WholeType;
import com.forsakenblank.omen.weapon.WeaponSettings;

/** Server settings that do not belong to one feature. */
public final class ServerSettings {
	public static final SettingPage LIVES_PAGE = SettingPage.server("lives", "Lives and health");
	private static final SettingPage STORAGE_PAGE = SettingPage.server("storage", "Storage");
	private static final SettingPage CLIENT_MODE_PAGE = SettingPage.server("client_mode", "Client mode");

	public static final Setting<ClientMode> CLIENT_MODE = CLIENT_MODE_PAGE.group("joining", "Joining").add(
		Setting.of("mode", new ChoiceType<>(ClientMode.class), ClientMode.OPTIONAL)
			.name("Who needs Omen")
			.describe("Everyone: players without Omen are kicked with an explanation. Optional: they can join and use commands, but nothing that needs Omen on their own game.")
			.gameWide()
			.onChange(omen -> omen.handshake.applyMode()));

	/** 0 is no limit. Use {@link MaxHearts#limit} to get it as health. */
	public static final Setting<Integer> MAX_HEARTS = LIVES_PAGE.group("health", "Health").add(
		Setting.of("max_hearts", new WholeType(0, MaxHearts.MOST), 0)
			.name("Max hearts")
			.describe("Nobody can have more hearts than this, whatever they get from anywhere. Golden hearts count too. 0 is no limit.")
			.gameWide()
			.onChange(MaxHearts::refreshAll));

	public static final Setting<Integer> ENDER_CHEST_ROWS = STORAGE_PAGE.group("ender_chest", "Ender Chest").add(
		Setting.of("ender_chest_rows", new WholeType(EnderChestSize.FEWEST, EnderChestSize.MOST), EnderChestSize.FEWEST)
			.name("Ender Chest rows")
			.describe("How big Ender Chests are. Making them smaller never deletes anything. The items in hidden rows come back when they are made bigger again.")
			.gameWide()
			.onChange(EnderChestSize::changed));

	private ServerSettings() {
	}

	public static void register() {
		LivesSettings.register();
		DeadSettings.register();
		SettingRegistry.register(LIVES_PAGE);
		RuleSettings.registerFirst();
		MessageSettings.register();
		NameSettings.register();
		SettingRegistry.register(STORAGE_PAGE);
		ModerationSettings.register();
		EventSettings.register();
		WeaponSettings.register();
		NullSettings.register();
		TemporarySettings.register();
		RuleSettings.registerCommands();
		SettingRegistry.register(CLIENT_MODE_PAGE);
	}
}
