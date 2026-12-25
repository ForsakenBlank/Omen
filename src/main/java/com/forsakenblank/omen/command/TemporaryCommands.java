package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.PlayerData;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.permission.TempGrant;
import com.forsakenblank.omen.setting.DurationType;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;

/** {@code /omen temp} */
final class TemporaryCommands {
	private static final String PLAYER = "player";
	private static final String ROLE = "role";
	private static final String FEATURE = "feature";
	private static final String TIME = "time";
	private static final String LEVELS = "levels";
	private static final DurationType LENGTH = new DurationType(TimeUnit.SECONDS.toMillis(1), TimeUnit.DAYS.toMillis(365));

	private TemporaryCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("temp")
			.requires(CommandTools.visible((omen, actor) -> omen.permissions.allowed(actor, AdminTool.ROLES.node()) || omen.permissions.allowed(actor, AdminTool.ACCESS.node())))
			.then(Commands.literal("list")
				.executes(CommandTools.admin(TemporaryCommands::listAll))
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> list(call, call.player(PLAYER))))))
			.then(Commands.literal("role").then(CommandTools.player(PLAYER).then(CommandTools.role(ROLE)
				.then(CommandTools.word(TIME, call -> Stream.of("1m", "10m", "1h", "1d")).executes(CommandTools.admin(TemporaryCommands::giveRole))))))
			.then(Commands.literal("give").then(CommandTools.player(PLAYER).then(CommandTools.word(FEATURE, TemporaryCommands::featureIds)
				.then(CommandTools.word(TIME, call -> Stream.of("1m", "10m", "1h", "1d"))
					.executes(CommandTools.admin(call -> giveFeature(call, "")))
					.then(CommandTools.rest(LEVELS)
						.suggests(CommandTools.suggest(call -> Stream.of("all", "1", "2", "3", "1,3", "all edit")))
						.executes(CommandTools.admin(call -> giveFeature(call, call.text(LEVELS)))))))))
			.then(Commands.literal("remove").then(CommandTools.player(PLAYER)
				.then(Commands.literal(ROLE).then(CommandTools.word(ROLE, call -> heldIds(call, TempGrant.Kind.ROLE))
					.executes(CommandTools.admin(call -> remove(call, TempGrant.Kind.ROLE, call.id(ROLE))))))
				.then(Commands.literal(FEATURE).then(CommandTools.word(FEATURE, call -> heldIds(call, TempGrant.Kind.FEATURE))
					.executes(CommandTools.admin(call -> remove(call, TempGrant.Kind.FEATURE, call.id(FEATURE))))))));
	}

	private static Stream<String> featureIds(CommandCall call) {
		return FeatureRegistry.all().stream().map(Feature::id);
	}

	/** Only for suggestions, so this never looks up a name at Mojang. */
	private static Stream<String> heldIds(CommandCall call, TempGrant.Kind kind) {
		return call.omen().players.loaded().stream()
			.filter(data -> data.name.equalsIgnoreCase(call.text(PLAYER)))
			.flatMap(data -> data.temporary.stream())
			.filter(grant -> grant.kind() == kind)
			.map(TempGrant::target)
			.distinct();
	}

	private static void giveRole(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		Role role = call.role(ROLE);
		long time = LENGTH.parse(call.text(TIME));
		call.omen().access.giveTemporaryRole(call.actor(), role, target, time);
		call.reply(Text.tr("temp.gave_role", "%s has the role %s for %s.", target.name(), role.displayName(), DurationType.text(time)));
	}

	private static void giveFeature(CommandCall call, String details) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		Feature feature = FeatureRegistry.require(call.id(FEATURE));
		long time = LENGTH.parse(call.text(TIME));
		int levels = Levels.NONE;
		boolean edit = false;

		for (String word : details.toLowerCase(Locale.ROOT).trim().split("[,\\s]+")) {
			switch (word) {
				case "" -> { }
				case "all" -> levels = Levels.ALL;
				case "edit" -> edit = true;
				default -> {
					if (!word.matches("\\d{1,2}") || Integer.parseInt(word) < 1 || Integer.parseInt(word) > Levels.MAX) {
						throw new RefusedException(Text.tr("access.bad_levels", "\"%s\" does not work here. Type levels such as 1,3 or all, and add edit if they may change the settings for themselves.", word));
					}

					levels |= Levels.only(Integer.parseInt(word));
				}
			}
		}

		if (levels == Levels.NONE) {
			levels = Levels.ALL;
		}

		call.omen().access.giveTemporaryFeature(call.actor(), feature, target, levels, edit, time);
		Component what = levels == Levels.ALL || feature.levels() == 1
			? feature.name()
			: Text.tr("temp.levels", "%s (level %s)", feature.name(), Levels.format(levels));
		call.reply(Text.tr("temp.gave_feature", "%s has %s for %s.", target.name(), what, DurationType.text(time)));
	}

	private static void remove(CommandCall call, TempGrant.Kind kind, String id) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		call.omen().access.removeTemporary(call.actor(), target, kind, id);
		call.reply(Text.tr("temp.removed", "Took it away from %s.", target.name()));
	}

	private static void list(CommandCall call, NameAndId target) {
		if (!show(call, target.id(), target.name())) {
			call.reply(Text.tr("temp.none_for", "%s has nothing for a time.", target.name()));
		}
	}

	private static void listAll(CommandCall call) {
		OmenServer omen = call.omen();
		boolean any = false;

		for (PlayerData data : List.copyOf(omen.players.loaded())) {
			any |= show(call, data.id, omen.players.name(data.id));
		}

		if (!any) {
			call.reply(Text.tr("temp.none", "Nobody who was looked at since the server started has anything for a time."));
		}
	}

	private static boolean show(CommandCall call, java.util.UUID player, String name) {
		List<TempGrant> grants = call.omen().temporary.of(player);
		long now = System.currentTimeMillis();

		for (TempGrant grant : grants) {
			Component left = Text.value(DurationType.secondsLeft(grant.left(now)));
			call.reply(grant.isPaused()
				? Text.tr("temp.line_paused", "%s: %s, %s left, paused while offline", name, call.omen().temporary.describe(grant), left)
				: Text.tr("temp.line", "%s: %s, %s left", name, call.omen().temporary.describe(grant), left));
		}

		return !grants.isEmpty();
	}
}
