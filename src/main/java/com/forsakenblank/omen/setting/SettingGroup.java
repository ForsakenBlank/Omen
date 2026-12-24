package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.network.chat.Component;

/** Settings that are shown under one heading and can be reset together. */
public final class SettingGroup {
	private final SettingPage page;
	private final String key;
	private final String name;
	private final List<Setting<?>> settings = new ArrayList<>();

	SettingGroup(SettingPage page, String key, String name) {
		this.page = page;
		this.key = key;
		this.name = name;
	}

	public <T> Setting<T> add(Setting.Builder<T> builder) {
		Setting<T> setting = builder.build(this);

		if (this.page.setting(setting.key()) != null) {
			throw new IllegalStateException("Setting " + setting.id() + " exists twice");
		}

		this.settings.add(setting);
		return setting;
	}

	public String id() {
		return this.page.id() + "." + this.key;
	}

	public SettingPage page() {
		return this.page;
	}

	public Component name() {
		return Text.tr("group." + this.key, this.name);
	}

	public List<Setting<?>> settings() {
		return Collections.unmodifiableList(this.settings);
	}
}
