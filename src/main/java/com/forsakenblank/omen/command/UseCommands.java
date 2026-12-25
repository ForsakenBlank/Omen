package com.forsakenblank.omen.command;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Nodes;

import java.util.stream.Stream;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/** {@code /omen use}, {@code /omen usefor} and the short commands of features such as {@code /cloak} */
final class UseCommands {
	private static final String FEATURE = "feature";
	private static final String LEVEL = "level";
	private static final String OPTIONS = "options";
	private static final String PLAYER = "player";

	private UseCommands() {
	}

	@FunctionalInterface
	private interface User {
		ServerPlayer find(CommandCall call) throws RefusedException;
	}

	@FunctionalInterface
	private interface Finder {
		Feature find(CommandCall call) throws RefusedException;
	}

	static LiteralArgumentBuilder<CommandSourceStack> use() {
		return Commands.literal("use")
			.requires(CommandTools.visible((omen, actor) -> FeatureRegistry.all().stream().anyMatch(feature -> canUse(omen, actor, feature))))
			.then(useTree(
				CommandTools.word(FEATURE, call -> FeatureRegistry.all().stream().filter(feature -> canUse(call.omen(), call.actor(), feature)).map(Feature::id)),
				call -> FeatureRegistry.require(call.id(FEATURE)),
				call -> call.actor().requirePlayer(),
				false));
	}

	/** Works as if the target typed it, so they still need the permission and pay the cost. Nobody acts for the owner. */
	static LiteralArgumentBuilder<CommandSourceStack> useFor() {
		return Commands.literal("usefor").requires(CommandTools.has(AdminTool.USE_FOR))
			.then(CommandTools.player(PLAYER)
				.then(useTree(
					CommandTools.word(FEATURE, call -> FeatureRegistry.all().stream().map(Feature::id)),
					call -> FeatureRegistry.require(call.id(FEATURE)),
					call -> {
						ServerPlayer player = CommandTools.online(call, PLAYER);
						call.omen().permissions.requireNotOwner(call.actor(), player.getUUID());
						return player;
					},
					true)));
	}

	/** Registers short commands, except for names another mod already has. */
	static void registerShort(CommandDispatcher<CommandSourceStack> dispatcher) {
		for (Feature feature : FeatureRegistry.all()) {
			String name = feature.command();

			if (name == null) {
				continue;
			}

			if (dispatcher.getRoot().getChild(name) != null) {
				Omen.LOGGER.warn("Another mod already uses /{}. Use /omen use {} instead.", name, feature.id());
				continue;
			}

			LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(name).requires(CommandTools.visible((omen, actor) -> canUse(omen, actor, feature)));
			Finder itself = call -> feature;
			User self = call -> call.actor().requirePlayer();
			dispatcher.register(feature.takesLevel()
				? useTree(command, itself, self, false)
				: command.executes(CommandTools.run(call -> use(call, itself, self, 0, ""))).then(options(itself, self, false, false)));
		}
	}

	private static boolean canUse(OmenServer omen, Actor actor, Feature feature) {
		return omen.permissions.allowed(actor, Nodes.feature(feature.id()));
	}

	/** Adds {@code [level] [options]}. The level can be left out. A number for something without levels goes to its options. */
	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T useTree(T parent, Finder feature, User user, boolean admin) {
		return parent
			.executes(command(admin, call -> use(call, feature, user, 0, "")))
			.then(Commands.argument(LEVEL, IntegerArgumentType.integer(1))
				.suggests(CommandTools.suggest(call -> levels(call, feature)))
				.executes(command(admin, call -> use(call, feature, user, call.number(LEVEL), "")))
				.then(options(feature, user, admin, true)))
			.then(options(feature, user, admin, false));
	}

	private static ArgumentBuilder<CommandSourceStack, ?> options(Finder feature, User user, boolean admin, boolean withLevel) {
		return CommandTools.rest(OPTIONS)
			.suggests((context, builder) -> {
				OmenServer omen = OmenServer.get();
				Actor actor = Actor.of(context.getSource());
				Feature found = omen == null || actor == null ? null : findOrNull(new CommandCall(omen, actor, context), feature);
				// Another player is not looked up here, because that would happen on every key.
				return found == null ? builder.buildFuture() : found.suggestOptions(omen, admin ? null : actor.player(), builder);
			})
			.executes(command(admin, call -> use(call, feature, user, withLevel ? call.number(LEVEL) : 0, call.text(OPTIONS))));
	}

	private static Command<CommandSourceStack> command(boolean admin, CommandTools.Body body) {
		return admin ? CommandTools.admin(body) : CommandTools.run(body);
	}

	private static void use(CommandCall call, Finder feature, User user, int level, String options) throws RefusedException {
		Feature found = feature.find(call);

		if (level > 0 && !found.takesLevel()) {
			call.omen().features.use(user.find(call), found, 0, (level + " " + options).trim());
		} else {
			call.omen().features.use(user.find(call), found, level, options);
		}
	}

	private static Stream<String> levels(CommandCall call, Finder feature) {
		Feature found = findOrNull(call, feature);

		if (found == null || found.levels() == 1) {
			return Stream.empty();
		}

		return Stream.iterate(1, level -> level <= found.levels(), level -> level + 1).map(String::valueOf);
	}

	private static @Nullable Feature findOrNull(CommandCall call, Finder feature) {
		try {
			return feature.find(call);
		} catch (RefusedException e) {
			return null;
		}
	}
}
