package com.forsakenblank.omen.net;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.Access;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** Works out what the screen of a player or role looks like, for {@link PreviewPayload}. */
public final class Preview {
	private Preview() {
	}

	public static void showPlayer(OmenServer omen, ServerPlayer viewer, NameAndId target) {
		UUID id = target.id();
		send(omen, viewer, Text.plain(target.name()), omen.permissions.isOwner(id),
			node -> omen.permissions.check(id, node),
			new Values() {
				@Override
				public <T> T of(Setting<T> setting) {
					return omen.settings.get(setting, id);
				}
			});
	}

	public static void showRole(OmenServer omen, ServerPlayer viewer, Role role) {
		send(omen, viewer, Text.tr("temp.role", "the role %s", role.displayName()), false,
			node -> omen.permissions.ofOnlyRole(role, node),
			new Values() {
				@Override
				public <T> T of(Setting<T> setting) {
					return omen.settings.ofOnlyRole(setting, role);
				}
			});
	}

	/** The values of settings as they count for whoever is previewed. */
	private interface Values {
		<T> T of(Setting<T> setting);
	}

	private static void send(OmenServer omen, ServerPlayer viewer, Component name, boolean owner, Function<String, Access> access, Values values) {
		Actor actor = Actor.of(viewer);
		List<AccessPayload.FeatureAccess> features = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			Access found = access.apply(Nodes.feature(feature.id()));
			int levels = found.allowed() ? found.levels() & Levels.upTo(feature.levels()) : Levels.NONE;

			if (levels != Levels.NONE) {
				Map<String, String> settings = new HashMap<>();
				feature.page().settings().forEach(setting -> settings.put(setting.key(), text(setting, values)));
				features.add(new AccessPayload.FeatureAccess(feature.id(), levels, found.edit(), settings));
			}
		}

		List<String> nodes = Nodes.single().stream().filter(node -> !Nodes.isForFeatures(node) && access.apply(node).allowed()).toList();
		Map<String, Map<String, String>> pages = new HashMap<>();

		for (SettingPage page : SettingRegistry.pages()) {
			// What the admin may not see themselves is not shown to them here either.
			if (!page.ofFeature() && nodes.contains(Nodes.settings(page)) && omen.settings.canSee(actor, page)) {
				Map<String, String> settings = new HashMap<>();
				page.settings().forEach(setting -> settings.put(setting.key(), text(setting, values)));
				pages.put(page.id(), settings);
			}
		}

		ServerPlayNetworking.send(viewer, new PreviewPayload(name, new AccessPayload(owner, features, nodes, false, List.of()), pages));
	}

	private static <T> String text(Setting<T> setting, Values values) {
		return setting.type().format(values.of(setting));
	}
}
