package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.setting.BooleanType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

/** The settings of temporary permissions. */
public final class TemporarySettings {
	public static final SettingPage PAGE = SettingPage.server("temporary", "Temporary access");

	public static final Setting<Boolean> PAUSE_OFFLINE = PAGE.group("time", "Time").add(
		Setting.of("pause_offline", BooleanType.INSTANCE, false)
			.name("Pause while offline")
			.describe("The time of a temporary role or ability stands still while the player is not on the server. Off: it keeps running. Changes count from the next time they leave."));

	private TemporarySettings() {
	}

	public static void register() {
		SettingRegistry.register(PAGE);
	}
}
