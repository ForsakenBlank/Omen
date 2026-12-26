package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.moves.Move;
import com.forsakenblank.omen.moves.MoveSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** {@code /omen moves}, NUL-17. */
public final class MoveCommands {
	private static final String MOVE = "move";
	private static final String NAME = "name";
	private static final String DUMMY = "dummy";
	private static final String SETTING = "setting";
	private static final String VALUE = "value";
	private static final String FILE = "file";

	private MoveCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("moves").requires(CommandTools.has(AdminTool.MOVES))
			.executes(CommandTools.run(MoveCommands::list))
			.then(Commands.literal("list").executes(CommandTools.run(MoveCommands::list)))
			.then(Commands.literal("record").executes(CommandTools.admin(MoveCommands::record)))
			.then(Commands.literal("stop").executes(CommandTools.admin(call -> stop(call, "")))
				.then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> stop(call, call.text(NAME))))))
			.then(Commands.literal("cancel").executes(CommandTools.admin(call -> {
				call.omen().moves.cancel(call.actor());
				call.reply(Text.tr("move.cancelled", "The recording is thrown away."));
			})))
			.then(Commands.literal("info").then(move().executes(CommandTools.run(MoveCommands::info))))
			.then(Commands.literal("try").then(move().executes(CommandTools.admin(call -> tryOut(call, null)))
				.then(CommandTools.word(DUMMY, call -> call.omen().dummies.all().stream().map(Dummy::name))
					.executes(CommandTools.admin(call -> tryOut(call, call.omen().dummies.require(call.text(DUMMY))))))))
			.then(Commands.literal("on").then(move().executes(CommandTools.admin(call -> set(call, find(call), MoveSettings.ON, true)))))
			.then(Commands.literal("off").then(move().executes(CommandTools.admin(call -> set(call, find(call), MoveSettings.ON, false)))))
			.then(Commands.literal("set").then(move().then(setting().then(CommandTools.rest(VALUE).suggests(MoveCommands::suggestValues)
				.executes(CommandTools.admin(call -> parse(call, find(call), setting(call), call.text(VALUE))))))))
			.then(Commands.literal("reset").then(move().then(setting().executes(CommandTools.admin(call -> set(call, find(call), setting(call), null))))))
			.then(Commands.literal("rename").then(move().then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				Move move = find(call);
				call.omen().moves.saved.rename(call.actor(), move, call.text(NAME));
				call.reply(Text.tr("move.renamed", "The move %s is now called %s.", Text.value(move.id()), Text.value(move.name())));
			})))))
			.then(Commands.literal("copy").then(move().then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				Move copy = call.omen().moves.saved.copy(call.actor(), find(call), call.text(NAME));
				call.reply(Text.tr("move.copied", "Made the copy %s.", Text.value(copy.id())));
			})))))
			.then(Commands.literal("delete").then(move().executes(CommandTools.admin(call -> {
				Move move = find(call);
				call.omen().moves.saved.delete(call.actor(), move);
				call.reply(Text.tr("move.deleted", "Deleted the move %s.", Text.value(move.name())));
			}))))
			.then(Commands.literal("export").then(move().executes(CommandTools.admin(MoveCommands::export))))
			.then(Commands.literal("import").then(CommandTools.rest(FILE).suggests(MoveCommands::suggestFiles).executes(CommandTools.admin(MoveCommands::importFile))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> move() {
		return CommandTools.word(MOVE, call -> call.omen().moves.saved.all().stream().map(Move::id));
	}

	private static Move find(CommandCall call) throws RefusedException {
		return call.omen().moves.saved.require(call.id(MOVE));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> setting() {
		return CommandTools.word(SETTING, call -> MoveSettings.PAGE.settings().stream().map(Setting::key));
	}

	private static Setting<?> setting(CommandCall call) throws RefusedException {
		Setting<?> setting = MoveSettings.PAGE.setting(call.id(SETTING));

		if (setting == null) {
			throw new RefusedException(Text.tr("setting.unknown", "%s has no setting called %s.", find(call).name(), call.id(SETTING)));
		}

		return setting;
	}

	private static CompletableFuture<Suggestions> suggestValues(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
		Setting<?> setting = MoveSettings.PAGE.setting(context.getArgument(SETTING, String.class));
		return setting == null ? builder.buildFuture() : setting.type().suggest(builder);
	}

	private static CompletableFuture<Suggestions> suggestFiles(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.get();
		return omen == null ? builder.buildFuture() : omen.io.supply(ShareFolder.MOVES::list).thenCompose(files -> SharedSuggestionProvider.suggest(files, builder));
	}

	// Looking

	private static void list(CommandCall call) {
		if (call.omen().moves.saved.all().isEmpty()) {
			call.reply(Text.tr("move.none", "There are no moves yet. Stand near a test dummy, type %s, and show one.", Text.value("/omen moves record")));
			return;
		}

		call.reply(Text.title(AdminTool.MOVES.displayName()));

		for (Move move : call.omen().moves.saved.all()) {
			call.reply(Component.literal("- ")
				.append(Text.clickable(Text.value(move.name()), "/omen moves info " + move.id(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + move.id() + ") ")))
				.append(move.get(MoveSettings.ON) ? move.describe() : Text.muted(Text.tr("move.off", "switched off"))));
		}
	}

	private static void info(CommandCall call) throws RefusedException {
		Move move = find(call);
		call.reply(Text.title(Text.plain(move.name())));
		call.reply(move.describe());
		call.reply(CommandTools.line(Text.tr("move.needs", "Needs"), move.describeNeeds()));
		call.reply(call.omen().moves.describeUsers(move));

		for (SettingGroup group : MoveSettings.PAGE.groups()) {
			call.reply(group.name());
			group.settings().forEach(setting -> call.reply(line(move, setting)));
		}
	}

	private static <T> Component line(Move move, Setting<T> setting) {
		return Component.literal("  ")
			.append(Text.clickable(setting.name(), "/omen moves set " + move.id() + " " + setting.key() + " ", setting.description()))
			.append(Text.muted(Text.plain(" (" + setting.key() + "): ")))
			.append(Text.value(setting.type().format(move.get(setting))));
	}

	// Recording and trying

	/** The same command starts and stops it, so that one key is enough. */
	private static void record(CommandCall call) throws RefusedException {
		if (call.omen().moves.isRecording(call.actor().requirePlayer())) {
			stop(call, "");
			return;
		}

		Component target = call.omen().moves.record(call.actor());
		call.reply(Text.tr("move.started", "Show a move against %s. It is recorded as soon as you do something. End it with %s or the same command again.", target,
			Text.clickable(Text.value("/omen moves stop"), "/omen moves stop", Text.tr("click.type", "Click to type this command"))));
	}

	private static void stop(CommandCall call, String name) throws RefusedException {
		call.reply(call.omen().moves.saved(call.omen().moves.stop(call.actor(), name)));
	}

	private static void tryOut(CommandCall call, @Nullable Dummy dummy) throws RefusedException {
		Move move = find(call);
		Dummy target = call.omen().moves.tryOut(call.actor(), move, dummy);
		call.reply(Text.tr("move.trying", "A bot shows %s on %s.", Text.value(move.name()), Text.value(target.name())));
	}

	// Changing

	private static <T> void parse(CommandCall call, Move move, Setting<T> setting, String text) throws RefusedException {
		set(call, move, setting, setting.type().parse(text));
	}

	/** @param value null for the default */
	private static <T> void set(CommandCall call, Move move, Setting<T> setting, @Nullable T value) throws RefusedException {
		call.omen().moves.saved.set(call.actor(), move, setting, value);
		call.reply(Text.tr("items.changed", "%s of %s is now %s.", setting.name(), Text.value(move.name()), Text.value(setting.type().format(move.get(setting)))));
	}

	// Files

	private static void export(CommandCall call) throws RefusedException {
		Move move = find(call);
		String text = call.omen().moves.saved.export(call.actor(), move);
		CommandTools.whenRead(call, call.omen().io.supply(() -> ShareFolder.MOVES.write(move.id(), text)),
			Text.tr("move.export_failed", "The move could not be written to a file. The log has the details."),
			file -> call.reply(Text.tr("move.exported", "Saved %s in config/omen/moves on the server.", Text.value(file))));
	}

	private static void importFile(CommandCall call) {
		CommandTools.whenRead(call, call.omen().io.supply(() -> ShareFolder.MOVES.read(call.text(FILE).trim())),
			Text.tr("move.import_failed", "There is no file with this name in config/omen/moves, or it could not be read."),
			text -> imported(call.omen(), call.omen().moves.saved.importText(call.actor(), text), call::reply));
	}

	/** Tells what came out of importing a file. */
	public static void imported(OmenServer omen, Move move, Consumer<Component> reply) {
		reply.accept(Text.tr("move.imported", "Imported the move %s: %s.", Text.value(move.name()), move.describe()));
		reply.accept(omen.moves.describeUsers(move));
	}
}
