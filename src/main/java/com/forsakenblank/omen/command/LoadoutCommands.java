package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Grant;
import com.forsakenblank.omen.permission.Levels;
import com.forsakenblank.omen.permission.Loadout;
import com.forsakenblank.omen.permission.LoadoutStore;
import com.forsakenblank.omen.permission.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** {@code /omen loadout} */
final class LoadoutCommands {
	private static final String LOADOUT = "loadout";
	private static final String NAME = "name";
	private static final String PLAYER = "player";
	private static final String ROLE = "role";
	private static final String FEATURE = "feature";
	private static final String LEVELS = "levels";
	private static final String NUMBER = "number";

	private LoadoutCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("loadout").requires(CommandTools.has(AdminTool.LOADOUTS))
			.executes(CommandTools.admin(LoadoutCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(LoadoutCommands::list)))
			.then(Commands.literal("info").then(loadout().executes(CommandTools.admin(LoadoutCommands::info))))
			.then(Commands.literal("create").then(CommandTools.rest(NAME).executes(CommandTools.admin(LoadoutCommands::create))))
			.then(Commands.literal("save")
				.then(Commands.literal("me").then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
					ServerPlayer player = call.actor().requirePlayer();
					saved(call, call.omen().loadouts.saveFromPlayer(call.actor(), call.text(NAME), player.nameAndId()));
				}))))
				.then(Commands.literal(PLAYER).then(CommandTools.player(PLAYER).then(CommandTools.rest(NAME).executes(CommandTools.admin(call ->
					saved(call, call.omen().loadouts.saveFromPlayer(call.actor(), call.text(NAME), call.player(PLAYER))))))))
				.then(Commands.literal(ROLE).then(CommandTools.role(ROLE).then(CommandTools.rest(NAME).executes(CommandTools.admin(call ->
					saved(call, call.omen().loadouts.saveFromRole(call.actor(), call.text(NAME), call.role(ROLE)))))))))
			.then(Commands.literal("set").then(loadout().then(CommandTools.word(FEATURE, LoadoutCommands::featureIds)
				.executes(CommandTools.admin(call -> set(call, "")))
				.then(CommandTools.rest(LEVELS)
					.suggests(CommandTools.suggest(call -> Stream.of("all", "1", "1,2", "3")))
					.executes(CommandTools.admin(call -> set(call, call.text(LEVELS))))))))
			.then(Commands.literal("unset").then(loadout().then(CommandTools.word(FEATURE, call -> {
				Loadout found = null;

				for (Loadout one : call.omen().loadouts.all()) {
					if (one.id().equals(call.id(LOADOUT))) {
						found = one;
					}
				}

				return found == null ? Stream.empty() : found.features().keySet().stream();
			}).executes(CommandTools.admin(LoadoutCommands::unset)))))
			.then(Commands.literal("rename").then(loadout().then(CommandTools.rest(NAME).executes(CommandTools.admin(LoadoutCommands::rename)))))
			.then(Commands.literal("delete").then(loadout().executes(CommandTools.admin(LoadoutCommands::delete))))
			.then(Commands.literal("apply").then(loadout()
				.then(Commands.literal("me").executes(CommandTools.admin(call ->
					applied(call, call.omen().loadouts.applyToPlayer(call.actor(), find(call), call.actor().requirePlayer().nameAndId())))))
				.then(Commands.literal(PLAYER).then(CommandTools.player(PLAYER).executes(CommandTools.admin(call ->
					applied(call, call.omen().loadouts.applyToPlayer(call.actor(), find(call), call.player(PLAYER)))))))
				.then(Commands.literal(ROLE).then(CommandTools.role(ROLE).executes(CommandTools.admin(call ->
					applied(call, call.omen().loadouts.applyToRole(call.actor(), find(call), call.role(ROLE)))))))))
			.then(Commands.literal("undo")
				.executes(CommandTools.admin(call -> undo(call, 0)))
				.then(Commands.argument(NUMBER, IntegerArgumentType.integer(1)).executes(CommandTools.admin(call -> undo(call, call.number(NUMBER))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> loadout() {
		return CommandTools.word(LOADOUT, call -> call.omen().loadouts.all().stream().map(Loadout::id));
	}

	private static Loadout find(CommandCall call) throws RefusedException {
		return call.omen().loadouts.require(call.id(LOADOUT));
	}

	private static Stream<String> featureIds(CommandCall call) {
		return FeatureRegistry.all().stream().filter(LoadoutStore::fits).map(Feature::id);
	}

	private static void list(CommandCall call) {
		if (call.omen().loadouts.all().isEmpty()) {
			call.reply(Text.tr("loadout.none", "There are no loadouts yet. Make one with %s.", Text.value("/omen loadout create <name>")));
		} else {
			call.reply(Text.title(Text.tr("loadout.list", "Loadouts")));
			call.omen().loadouts.all().forEach(one -> call.reply(Component.literal("- ")
				.append(Text.clickable(Text.value(one.name()), "/omen loadout info " + one.id(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + one.id() + ")")))));
		}

		List<LoadoutStore.Application> history = call.omen().loadouts.history();

		if (!history.isEmpty()) {
			call.reply(Text.muted(Text.tr("loadout.applied", "Given lately, newest first:")));
			history.forEach(application -> call.reply(Component.literal("  #" + application.number() + " ")
				.append(application.describe())
				.append(Text.muted(Text.plain(", " + application.by())))));
		}
	}

	private static void info(CommandCall call) throws RefusedException {
		Loadout loadout = find(call);
		call.reply(Text.title(Text.plain(loadout.name())));
		List<Component> parts = new ArrayList<>();
		loadout.features().forEach((id, grant) -> {
			Feature feature = FeatureRegistry.get(id);
			Component name = feature == null ? Component.literal(id) : feature.name();
			parts.add(feature == null || feature.levels() == 1 ? name : Text.tr("access.info_levels", "%s (%s)", name, Levels.format(grant.levels())));
		});
		call.reply(CommandTools.line(Text.tr("loadout.has", "Gives"), CommandTools.join(parts)));
	}

	private static void create(CommandCall call) throws RefusedException {
		Loadout loadout = call.omen().loadouts.create(call.actor(), call.text(NAME));
		call.reply(Text.tr("loadout.created", "Created the loadout %s. Add abilities and traits with %s.", Text.value(loadout.name()),
			Text.value("/omen loadout set " + loadout.id() + " <feature>")));
	}

	private static void saved(CommandCall call, Loadout loadout) {
		call.reply(Text.tr("loadout.saved", "Saved the loadout %s with %s abilities and traits.", Text.value(loadout.name()), loadout.features().size()));
	}

	private static void set(CommandCall call, String details) throws RefusedException {
		Loadout loadout = find(call);
		Feature feature = FeatureRegistry.require(call.id(FEATURE));
		int levels = Levels.NONE;

		for (String word : details.toLowerCase(Locale.ROOT).trim().split("[,\\s]+")) {
			if (word.equals("all")) {
				levels = Levels.ALL;
			} else if (word.matches("\\d{1,2}") && Integer.parseInt(word) >= 1 && Integer.parseInt(word) <= Levels.MAX) {
				levels |= Levels.only(Integer.parseInt(word));
			} else if (!word.isEmpty()) {
				throw new RefusedException(Text.tr("access.bad_levels", "\"%s\" does not work here. Type levels such as 1,3 or all, and add edit if they may change the settings for themselves.", word));
			}
		}

		call.omen().loadouts.set(call.actor(), loadout, feature, Grant.allow(levels == Levels.NONE ? Levels.ALL : levels, false));
		call.reply(Text.tr("loadout.changed", "Changed %s.", Text.value(loadout.name())));
	}

	private static void unset(CommandCall call) throws RefusedException {
		Loadout loadout = find(call);
		Feature feature = FeatureRegistry.require(call.id(FEATURE));
		call.omen().loadouts.set(call.actor(), loadout, feature, null);
		call.reply(Text.tr("loadout.changed", "Changed %s.", Text.value(loadout.name())));
	}

	private static void rename(CommandCall call) throws RefusedException {
		Loadout loadout = find(call);
		call.omen().loadouts.rename(call.actor(), loadout, call.text(NAME));
		call.reply(Text.tr("loadout.renamed", "The loadout %s is now shown as %s.", Text.value(loadout.id()), Text.value(loadout.name())));
	}

	private static void delete(CommandCall call) throws RefusedException {
		Loadout loadout = find(call);
		call.omen().loadouts.delete(call.actor(), loadout);
		call.reply(Text.tr("loadout.deleted", "Deleted the loadout %s.", Text.value(loadout.name())));
	}

	private static void applied(CommandCall call, LoadoutStore.Application application) {
		call.reply(Text.tr("loadout.done", "Gave %s. To take it back: %s.", application.describe(), Text.value("/omen loadout undo " + application.number())));
	}

	private static void undo(CommandCall call, int number) throws RefusedException {
		int skipped = call.omen().loadouts.undo(call.actor(), number);
		call.reply(skipped == 0
			? Text.tr("loadout.undone", "Taken back.")
			: Text.tr("loadout.undone_some", "Taken back. %s were changed since and were left alone.", skipped));
	}
}
