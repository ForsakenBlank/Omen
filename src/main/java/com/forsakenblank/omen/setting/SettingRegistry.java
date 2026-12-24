package com.forsakenblank.omen.setting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/** Every settings page. Filled while the game starts, and the same on every world. */
public final class SettingRegistry {
	private static final Map<String, SettingPage> PAGES = new LinkedHashMap<>();

	private SettingRegistry() {
	}

	public static void register(SettingPage page) {
		if (PAGES.putIfAbsent(page.id(), page) != null) {
			throw new IllegalStateException("Settings page " + page.id() + " exists twice");
		}
	}

	public static Collection<SettingPage> pages() {
		return Collections.unmodifiableCollection(PAGES.values());
	}

	public static @Nullable SettingPage page(String id) {
		return PAGES.get(id);
	}

	/** Every setting of every page. */
	public static List<Setting<?>> settings() {
		List<Setting<?>> settings = new ArrayList<>();
		PAGES.values().forEach(page -> settings.addAll(page.settings()));
		return settings;
	}

	/** Finds a setting by its full ID. */
	public static @Nullable Setting<?> setting(String id) {
		int dot = id.indexOf('.');
		SettingPage page = dot < 0 ? null : PAGES.get(id.substring(0, dot));
		return page == null ? null : page.setting(id.substring(dot + 1));
	}

	/** Finds a group by its full ID. */
	public static @Nullable SettingGroup group(String id) {
		for (SettingPage page : PAGES.values()) {
			for (SettingGroup group : page.groups()) {
				if (group.id().equals(id)) {
					return group;
				}
			}
		}

		return null;
	}
}
