package com.forsakenblank.omen.core;

import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

/** Server settings that do not belong to one feature. */
public final class ServerSettings {
	private static final SettingPage CLIENT_MODE_PAGE = SettingPage.server("client_mode", "Client mode");

	public static final Setting<ClientMode> CLIENT_MODE = CLIENT_MODE_PAGE.group("joining", "Joining").add(
		Setting.of("mode", new ChoiceType<>(ClientMode.class), ClientMode.OPTIONAL)
			.name("Who needs Omen")
			.describe("Everyone: players without Omen are kicked with an explanation. Optional: they can join and use commands, but nothing that needs Omen on their own game.")
			.gameWide()
			.onChange(omen -> omen.handshake.applyMode()));

	private ServerSettings() {
	}

	public static void register() {
		SettingRegistry.register(CLIENT_MODE_PAGE);
	}
}
