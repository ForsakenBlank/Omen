package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.ShareFolder;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Preset;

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
import net.minecraft.network.chat.MutableComponent;

/** {@code /omen preset} */
public final class PresetCommands {
	private static final String PRESET = "preset";
	private static final String NAME = "name";
	private static final String FILE = "file";

	private PresetCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("preset").requires(CommandTools.has(AdminTool.PRESETS))
			.executes(CommandTools.admin(PresetCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(PresetCommands::list)))
			.then(Commands.literal("save").then(CommandTools.rest(NAME).executes(CommandTools.admin(PresetCommands::save))))
			.then(Commands.literal("use").then(preset().executes(CommandTools.admin(PresetCommands::use))))
			.then(Commands.literal("update").then(preset().executes(CommandTools.admin(PresetCommands::update))))
			.then(Commands.literal("rename").then(preset()
				.then(CommandTools.rest(NAME).executes(CommandTools.admin(PresetCommands::rename)))))
			.then(Commands.literal("delete").then(preset().executes(CommandTools.admin(PresetCommands::delete))))
			.then(Commands.literal("export").then(preset().executes(CommandTools.admin(PresetCommands::export))))
			.then(Commands.literal("import").then(CommandTools.rest(FILE)
				.suggests(PresetCommands::suggestFiles)
				.executes(CommandTools.admin(PresetCommands::importFile))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> preset() {
		return CommandTools.word(PRESET, call -> call.omen().presets.all().stream().map(Preset::id));
	}

	private static Preset find(CommandCall call) throws RefusedException {
		return call.omen().presets.require(call.id(PRESET));
	}

	private static CompletableFuture<Suggestions> suggestFiles(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.get();
		return omen == null ? builder.buildFuture() : omen.io.supply(ShareFolder.PRESETS::list).thenCompose(files -> SharedSuggestionProvider.suggest(files, builder));
	}

	private static void list(CommandCall call) {
		if (call.omen().presets.all().isEmpty()) {
			call.reply(Text.tr("preset.none", "There are no presets yet. Make one of the settings as they are now with %s.", Text.value("/omen preset save <name>")));
			return;
		}

		call.reply(Text.title(Text.tr("preset.list", "Settings presets")));

		for (Preset preset : call.omen().presets.all()) {
			MutableComponent line = Component.literal("- ")
				.append(Text.clickable(Text.value(preset.name()), "/omen preset use " + preset.id(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + preset.id() + ")")));

			if (call.omen().presets.isInUse(preset)) {
				line.append(" ").append(Text.tr("preset.in_use", "In use now"));
			}

			call.reply(line);
		}
	}

	private static void save(CommandCall call) throws RefusedException {
		Preset preset = call.omen().presets.create(call.actor(), call.text(NAME));
		call.reply(Text.tr("preset.saved", "Saved the settings as the preset %s.", Text.value(preset.name())));
	}

	private static void use(CommandCall call) throws RefusedException {
		Preset preset = find(call);
		int count = call.omen().presets.use(call.actor(), preset);
		call.reply(Text.tr("preset.used", "The settings are now those of %s. Settings that changed: %s.", Text.value(preset.name()), count));
	}

	private static void update(CommandCall call) throws RefusedException {
		Preset preset = find(call);
		call.omen().presets.update(call.actor(), preset);
		call.reply(Text.tr("preset.updated", "%s now has the settings as they are now.", Text.value(preset.name())));
	}

	private static void rename(CommandCall call) throws RefusedException {
		Preset preset = find(call);
		call.omen().presets.rename(call.actor(), preset, call.text(NAME));
		call.reply(Text.tr("preset.renamed", "The preset %s is now shown as %s.", Text.value(preset.id()), Text.value(preset.name())));
	}

	private static void delete(CommandCall call) throws RefusedException {
		Preset preset = find(call);
		call.omen().presets.delete(call.actor(), preset);
		call.reply(Text.tr("preset.deleted", "Deleted the preset %s.", Text.value(preset.name())));
	}

	private static void export(CommandCall call) throws RefusedException {
		Preset preset = find(call);
		String text = call.omen().presets.export(call.actor(), preset);
		CommandTools.whenRead(call, call.omen().io.supply(() -> ShareFolder.PRESETS.write(preset.id(), text)),
			Text.tr("preset.export_failed", "The preset could not be written to a file. The log has the details."),
			file -> call.reply(Text.tr("preset.exported", "Saved %s in config/omen/presets on the server.", Text.value(file))));
	}

	private static void importFile(CommandCall call) {
		CommandTools.whenRead(call, call.omen().io.supply(() -> ShareFolder.PRESETS.read(call.text(FILE).trim())),
			Text.tr("preset.import_failed", "There is no file with this name in config/omen/presets, or it could not be read."),
			text -> imported(call.omen().presets.importText(call.actor(), text), call::reply));
	}

	/** Tells what came out of importing a file. */
	public static void imported(Preset preset, Consumer<Component> reply) {
		reply.accept(Text.tr("preset.imported", "Imported the preset %s. Use it to change the settings.", Text.value(preset.name())));

		if (preset.settings().unusable() > 0) {
			reply.accept(Text.bad(Text.tr("preset.unusable", "%s settings in it do not work in this version of Omen and are ignored.", preset.settings().unusable())));
		}
	}
}
