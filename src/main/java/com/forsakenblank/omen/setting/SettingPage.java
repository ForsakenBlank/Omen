package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** One page of settings: a part of the server settings, or everything of one feature. Has its own permission. */
public final class SettingPage {
	private final String id;
	private final String name;
	private final boolean ofFeature;
	private final List<SettingGroup> groups = new ArrayList<>();

	private SettingPage(String id, String name, boolean ofFeature) {
		this.id = id;
		this.name = name;
		this.ofFeature = ofFeature;
	}

	public static SettingPage server(String id, String name) {
		return new SettingPage(id, name, false);
	}

	/** For things that each have values of their own, such as saved items. Not a page of the server, so it is never registered. */
	public static SettingPage saved(String id, String name) {
		return new SettingPage(id, name, false);
	}

	/** A feature's page has the same ID as the feature. */
	public static SettingPage feature(String id, String name) {
		return new SettingPage(id, name, true);
	}

	/** Gives the group with this key, and makes it when it is new. */
	public SettingGroup group(String key, String name) {
		String id = this.id + "." + key;

		for (SettingGroup group : this.groups) {
			if (group.id().equals(id)) {
				return group;
			}
		}

		SettingGroup group = new SettingGroup(this, key, name);
		this.groups.add(group);
		return group;
	}

	public String id() {
		return this.id;
	}

	public Component name() {
		return Text.tr("page." + this.id, this.name);
	}

	public boolean ofFeature() {
		return this.ofFeature;
	}

	public List<SettingGroup> groups() {
		return Collections.unmodifiableList(this.groups);
	}

	public List<Setting<?>> settings() {
		List<Setting<?>> settings = new ArrayList<>();
		this.groups.forEach(group -> settings.addAll(group.settings()));
		return settings;
	}

	/** Finds a setting of this page by its full ID. */
	public @Nullable Setting<?> find(String id) {
		return id.startsWith(this.id + ".") ? this.setting(id.substring(this.id.length() + 1)) : null;
	}

	public @Nullable Setting<?> setting(String key) {
		for (SettingGroup group : this.groups) {
			for (Setting<?> setting : group.settings()) {
				if (setting.key().equals(key)) {
					return setting;
				}
			}
		}

		return null;
	}
}
