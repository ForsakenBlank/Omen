package com.forsakenblank.omen.permission;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/**
 * The names of all permissions. {@code feature.cloak} is a feature, {@code settings.client_mode} is a settings page and
 * {@code admin.roles} is an admin tool. {@code feature.all}, {@code settings.all}, {@code admin.all} and {@code all} cover
 * everything in them, including what is added later.
 */
public final class Nodes {
	public static final String ALL = "all";
	static final String FEATURE = "feature.";
	static final String SETTINGS = "settings.";
	static final String ADMIN = "admin.";
	private static final List<String> WILDCARDS = List.of(ALL, FEATURE + ALL, SETTINGS + ALL, ADMIN + ALL);

	private Nodes() {
	}

	public static String feature(String feature) {
		return FEATURE + feature;
	}

	/** Changing the settings of a page, for the server, a role or any player. */
	public static String settings(SettingPage page) {
		return SETTINGS + page.id();
	}

	/** The permission that covers everything of the same kind. */
	static String category(String node) {
		int dot = node.indexOf('.');
		return dot < 0 ? ALL : node.substring(0, dot + 1) + ALL;
	}

	/** The permissions that cover several others. */
	public static List<String> wildcards() {
		return WILDCARDS;
	}

	static boolean isWildcard(String node) {
		return WILDCARDS.contains(node);
	}

	/** If levels, and use or edit, mean anything for this permission. */
	public static boolean isForFeatures(String node) {
		return node.equals(ALL) || node.startsWith(FEATURE);
	}

	/** Every single permission that exists, without the ones that cover several. */
	public static List<String> single() {
		List<String> nodes = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			nodes.add(feature(feature.id()));
		}

		for (SettingPage page : SettingRegistry.pages()) {
			nodes.add(settings(page));
		}

		for (AdminTool tool : AdminTool.values()) {
			nodes.add(tool.node());
		}

		return nodes;
	}

	/** Everything that can be granted. */
	public static List<String> all() {
		List<String> nodes = new ArrayList<>(WILDCARDS);
		nodes.addAll(single());
		return nodes;
	}

	/** The single permissions a permission covers. */
	static List<String> covered(String node) {
		if (!isWildcard(node)) {
			return List.of(node);
		}

		return single().stream().filter(other -> node.equals(ALL) || category(other).equals(node)).toList();
	}

	static @Nullable Feature featureOf(String node) {
		return node.startsWith(FEATURE) ? FeatureRegistry.get(node.substring(FEATURE.length())) : null;
	}

	/** What a permission is for, in words. */
	public static Component describe(String node) {
		Feature feature = featureOf(node);

		if (feature != null) {
			return Text.tr("node.feature", "Use %s", feature.name());
		}

		for (SettingPage page : SettingRegistry.pages()) {
			if (settings(page).equals(node)) {
				return Text.tr("node.settings", "Change the settings of %s", page.name());
			}
		}

		for (AdminTool tool : AdminTool.values()) {
			if (tool.node().equals(node)) {
				return tool.description();
			}
		}

		return switch (node) {
			case ALL -> Text.tr("node.all", "Everything in Omen");
			case FEATURE + ALL -> Text.tr("node.all_features", "Every ability, trait and tool");
			case SETTINGS + ALL -> Text.tr("node.all_settings", "Every settings page");
			case ADMIN + ALL -> Text.tr("node.all_admin", "Every admin tool");
			default -> Text.tr("node.unknown", "Not used by this version of Omen");
		};
	}
}
