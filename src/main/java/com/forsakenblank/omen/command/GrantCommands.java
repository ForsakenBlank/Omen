package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.Grant;
import com.forsakenblank.omen.permission.Grants;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Nodes;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import com.mojang.brigadier.builder.ArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** The allow, deny and clear commands, which are the same for roles and for players. */
final class GrantCommands {
	private static final String PERMISSION = "permission";

	private GrantCommands() {
	}

	/** Changes a grant of whatever the command is about. Null goes back to inherit. */
	@FunctionalInterface
	interface Change {
		void apply(CommandCall call, String node, @Nullable Grant grant) throws RefusedException;
	}

	/** Adds allow, deny and clear after an argument that says whose grants they are. */
	static <T extends ArgumentBuilder<CommandSourceStack, T>> T addTo(T parent, Function<CommandCall, @Nullable Grants> current, Change change) {
		return parent
			.then(Commands.literal("allow")
				.then(CommandTools.word(PERMISSION, call -> Nodes.all().stream())
					.executes(CommandTools.admin(call -> allow(call, "", change)))
					.then(CommandTools.rest("levels")
						.suggests(CommandTools.suggest(call -> Nodes.isForFeatures(node(call)) ? Stream.of("all", "all edit", "1", "1,2", "1,3 edit") : Stream.empty()))
						.executes(CommandTools.admin(call -> allow(call, call.text("levels"), change))))))
			.then(Commands.literal("deny")
				.then(CommandTools.word(PERMISSION, call -> Nodes.all().stream())
					.executes(CommandTools.admin(call -> apply(call, Grant.DENY, change)))))
			.then(Commands.literal("clear")
				.then(CommandTools.word(PERMISSION, call -> {
					Grants grants = current.apply(call);
					return grants == null ? Stream.empty() : grants.all().keySet().stream();
				})
					.executes(CommandTools.admin(call -> apply(call, null, change)))));
	}

	/** Reads the permission. The part before the dot can be left out for features. */
	static String node(CommandCall call) {
		String typed = call.id(PERMISSION);
		List<String> known = Nodes.all();
		return !known.contains(typed) && known.contains(Nodes.feature(typed)) ? Nodes.feature(typed) : typed;
	}

	private static void allow(CommandCall call, String details, Change change) throws RefusedException {
		if (!Nodes.isForFeatures(node(call))) {
			if (!details.isBlank()) {
				throw new RefusedException(Text.tr("access.no_levels", "%s has no levels. Leave out: %s", node(call), details));
			}

			apply(call, Grant.EVERYTHING, change);
			return;
		}

		int levels = Levels.NONE;
		boolean edit = false;

		for (String word : details.toLowerCase(Locale.ROOT).trim().split("[,\\s]+")) {
			switch (word) {
				case "" -> { }
				case "all" -> levels = Levels.ALL;
				case "edit" -> edit = true;
				case "use" -> edit = false;
				default -> levels |= level(word);
			}
		}

		apply(call, Grant.allow(levels == Levels.NONE ? Levels.ALL : levels, edit), change);
	}

	private static int level(String word) throws RefusedException {
		if (word.matches("\\d{1,2}")) {
			int level = Integer.parseInt(word);

			if (level >= 1 && level <= Levels.MAX) {
				return Levels.only(level);
			}
		}

		throw new RefusedException(Text.tr("access.bad_levels", "\"%s\" does not work here. Type levels such as 1,3 or all, and add edit if they may change the settings for themselves.", word));
	}

	private static void apply(CommandCall call, @Nullable Grant grant, Change change) throws RefusedException {
		String node = node(call);
		change.apply(call, node, grant);
		call.reply(Text.tr("access.changed", "%s is now: %s.", Text.value(node), Grant.describe(grant, Nodes.isForFeatures(node))));
	}

	/** Shows grants one per line. */
	static void show(CommandCall call, Grants grants) {
		if (grants.all().isEmpty()) {
			call.reply(Text.muted(Text.tr("access.no_grants", "  No permissions are set.")));
		}

		grants.all().forEach((node, grant) -> call.reply(Component.literal("  ")
			.append(Text.hover(Text.value(node), Nodes.describe(node)))
			.append(Text.muted(Text.plain(": " + Grant.describe(grant, Nodes.isForFeatures(node)))))));
	}
}
