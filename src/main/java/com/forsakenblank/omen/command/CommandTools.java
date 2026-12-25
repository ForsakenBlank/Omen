package com.forsakenblank.omen.command;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** Shared parts of all Omen commands. */
final class CommandTools {
	private CommandTools() {
	}

	@FunctionalInterface
	interface Body {
		void run(CommandCall call) throws RefusedException;
	}

	/** A command that anyone who can see it may run. */
	static Command<CommandSourceStack> run(Body body) {
		return context -> execute(context, body);
	}

	/** An admin command. Goes in the audit log, unless what it changed was logged already. */
	static Command<CommandSourceStack> admin(Body body) {
		return context -> execute(context, call -> {
			long before = call.omen().audit.recorded();
			body.run(call);

			if (call.omen().audit.recorded() == before) {
				call.omen().audit.record(call.actor(), "command", context.getInput(), "", "");
			}
		});
	}

	private static int execute(CommandContext<CommandSourceStack> context, Body body) {
		CommandSourceStack source = context.getSource();
		OmenServer omen = OmenServer.get();
		Actor actor = Actor.of(source);

		if (omen == null || actor == null) {
			CommandCall.fail(source, Text.tr("command.nobody", "Omen commands only work for players and the server console."));
			return 0;
		}

		omen.lives.actedBy(actor);

		try {
			body.run(new CommandCall(omen, actor, context));
			return Command.SINGLE_SUCCESS;
		} catch (RefusedException e) {
			CommandCall.fail(source, e.reason());
			return 0;
		}
	}

	/** Goes on with something after it was read on the IO thread. The answer goes to where the command came from. */
	static <T> void whenRead(CommandCall call, CompletableFuture<T> reading, Component failed, Continue<T> then) {
		Runnable answer = call.omen().console.later(() -> {
			if (reading.isCompletedExceptionally()) {
				Omen.LOGGER.error("Could not read what /{} needs", call.context().getInput(), reading.exceptionNow());
				CommandCall.fail(call.context().getSource(), failed);
				return;
			}

			try {
				then.run(reading.join());
			} catch (RefusedException e) {
				CommandCall.fail(call.context().getSource(), e.reason());
			}
		});
		reading.whenComplete((result, error) -> call.omen().server.execute(answer));
	}

	@FunctionalInterface
	interface Continue<T> {
		void run(T read) throws RefusedException;
	}

	/** Shows a command only to people this is true for. */
	static Predicate<CommandSourceStack> visible(BiPredicate<OmenServer, Actor> test) {
		return source -> {
			OmenServer omen = OmenServer.get();
			Actor actor = Actor.of(source);
			return omen != null && actor != null && test.test(omen, actor);
		};
	}

	static Predicate<CommandSourceStack> has(AdminTool tool) {
		return visible((omen, actor) -> omen.permissions.allowed(actor, tool.node()));
	}

	static RequiredArgumentBuilder<CommandSourceStack, String> word(String name, Function<CommandCall, Stream<String>> suggestions) {
		return Commands.argument(name, StringArgumentType.word()).suggests(suggest(suggestions));
	}

	/** Takes the rest of the line. */
	static RequiredArgumentBuilder<CommandSourceStack, String> rest(String name) {
		return Commands.argument(name, StringArgumentType.greedyString());
	}

	static SuggestionProvider<CommandSourceStack> suggest(Function<CommandCall, Stream<String>> suggestions) {
		return (context, builder) -> {
			OmenServer omen = OmenServer.get();
			Actor actor = Actor.of(context.getSource());

			return omen == null || actor == null
				? builder.buildFuture()
				: SharedSuggestionProvider.suggest(suggestions.apply(new CommandCall(omen, actor, context)), builder);
		};
	}

	/** An online player, or the name or UUID of an offline one. */
	static RequiredArgumentBuilder<CommandSourceStack, String> player(String name) {
		return word(name, CommandTools::onlineNames);
	}

	/** Without players that whoever types this may not know about. */
	static Stream<String> onlineNames(CommandCall call) {
		return call.omen().identity.known(call.actor()).stream().map(player -> player.getGameProfile().name());
	}

	static RequiredArgumentBuilder<CommandSourceStack, String> role(String name) {
		return word(name, call -> call.omen().roles.all().stream().map(Role::id));
	}

	/** If someone is here, as far as whoever types this may know. */
	static boolean isOnline(CommandCall call, NameAndId target) {
		ServerPlayer player = call.omen().server.getPlayerList().getPlayer(target.id());
		return player != null && call.omen().identity.mayKnow(call.actor().player(), player);
	}

	/** Finds an online player, for things that only work while they are here. */
	static ServerPlayer online(CommandCall call, String argument) throws RefusedException {
		ServerPlayer player = call.omen().server.getPlayerList().getPlayer(call.player(argument).id());

		if (player == null || !call.omen().identity.mayKnow(call.actor().player(), player)) {
			throw new RefusedException(Text.tr("player.offline", "%s is not online.", call.text(argument)));
		}

		return player;
	}

	/** Puts parts next to each other with commas, or shows "none". */
	static Component join(List<? extends Component> parts) {
		if (parts.isEmpty()) {
			return Text.muted(Text.tr("none", "none"));
		}

		var result = Component.empty();

		for (int i = 0; i < parts.size(); i++) {
			result.append(i == 0 ? "" : ", ").append(parts.get(i));
		}

		return result;
	}

	/** A line such as "Colour: #FFFFFF". */
	static Component line(Component label, Component value) {
		return Component.empty().append(Text.muted(label)).append(Text.muted(Text.plain(": "))).append(value);
	}
}
