package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.Access;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Grants;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.LockdownService;
import com.forsakenblank.omen.permission.Nodes;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** {@code /omen access} */
final class AccessCommands {
	private static final String PLAYER = "player";

	private AccessCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("access").requires(CommandTools.has(AdminTool.ACCESS))
			.then(GrantCommands.addTo(
				CommandTools.player(PLAYER)
					.executes(CommandTools.admin(AccessCommands::info))
					.then(Commands.literal("check").then(CommandTools.word("permission", call -> Nodes.all().stream()).executes(CommandTools.admin(AccessCommands::check)))),
				AccessCommands::knownGrants,
				(call, node, grant) -> call.omen().access.setGrant(call.actor(), call.player(PLAYER), node, grant)));
	}

	/** Only for suggestions, which are asked for on every key. So this never looks up a name at Mojang. */
	private static @Nullable Grants knownGrants(CommandCall call) {
		return call.omen().players.loaded().stream()
			.filter(player -> player.name.equalsIgnoreCase(call.text(PLAYER)))
			.map(player -> player.grants)
			.findFirst()
			.orElse(null);
	}

	private static void info(CommandCall call) throws RefusedException {
		OmenServer omen = call.omen();
		NameAndId target = call.player(PLAYER);
		PlayerData data = omen.players.get(target.id());
		boolean owner = omen.permissions.isOwner(target.id());
		LockdownService.Lock lock = omen.lockdown.locks().get(target.id());
		call.reply(Text.title(Text.tr("access.title", "Access of %s", target.name())));

		if (owner) {
			call.reply(Text.tr("access.info_owner", "This is the owner, who can always use everything."));
		} else if (lock != null) {
			call.reply(Text.bad(Text.tr("access.info_locked", "Locked down by %s since %s.", lock.by(), CommandTimes.show(lock.since()))));
		}

		if (omen.server.getPlayerList().getPlayer(target.id()) != null) {
			String version = omen.handshake.version(target.id());
			call.reply(CommandTools.line(Text.tr("access.info_client", "Omen on their game"), version == null
				? Text.yesNo(false)
				: Text.value(version)));
		}

		call.reply(CommandTools.line(Text.tr("access.info_roles", "Roles"), CommandTools.join(omen.roles.of(target.id()).stream().map(Role::displayName).toList())));
		List<Component> temporary = new ArrayList<>();
		long now = System.currentTimeMillis();
		omen.temporary.of(target.id()).forEach(grant -> temporary.add(Text.tr("access.info_temporary_one", "%s, %s left",
			omen.temporary.describe(grant), DurationType.secondsLeft(grant.left(now)))));

		if (!temporary.isEmpty()) {
			call.reply(CommandTools.line(Text.tr("access.info_temporary", "For a time"), CommandTools.join(temporary)));
		}

		call.reply(Text.muted(Text.tr("access.info_own", "Permissions of their own:")));
		GrantCommands.show(call, data.grants);

		List<Component> features = new ArrayList<>();

		for (Feature feature : FeatureRegistry.all()) {
			int levels = omen.permissions.levels(target.id(), feature);

			if (levels != Levels.NONE) {
				features.add(feature.levels() == 1 ? feature.name() : Text.tr("access.info_levels", "%s (%s)", feature.name(), Levels.format(levels)));
			}
		}

		List<Component> others = new ArrayList<>();
		Nodes.single().stream()
			.filter(node -> !Nodes.isForFeatures(node) && omen.permissions.check(target.id(), node).allowed())
			.forEach(node -> others.add(Text.hover(Text.value(node), Nodes.describe(node))));
		call.reply(CommandTools.line(Text.tr("access.info_features", "Can use"), CommandTools.join(features)));
		call.reply(CommandTools.line(Text.tr("access.info_others", "Settings pages and admin tools"), CommandTools.join(others)));
	}

	private static void check(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		String node = GrantCommands.node(call);

		if (!Nodes.all().contains(node)) {
			throw new RefusedException(Text.tr("access.unknown_node", "There is no permission called %s.", node));
		}

		Access access = call.omen().permissions.check(target.id(), node);
		call.reply(Text.tr("access.check", "%s for %s: %s. Decided by %s.", Text.value(node), target.name(), Text.yesNo(access.allowed()), access.source()));

		if (access.allowed() && Nodes.isForFeatures(node)) {
			call.reply(Text.muted(Text.tr("access.check_levels", "Levels: %s. May change its settings for themselves: %s.", Levels.format(access.levels()), Text.yesNo(access.edit()))));
		}
	}
}
