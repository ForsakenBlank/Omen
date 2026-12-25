package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.ListType;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;
import com.forsakenblank.omen.setting.SettingPage;
import com.forsakenblank.omen.setting.SettingRegistry;
import com.forsakenblank.omen.setting.SettingScope;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** {@code /omen settings} and {@code /omen reset} */
final class SettingCommands {
	private static final String PAGE = "page";
	private static final String SETTING = "setting";
	private static final String VALUE = "value";
	private static final String ROLE = "role";
	private static final String PLAYER = "player";
	private static final String TARGET = "target";

	private SettingCommands() {
	}

	@FunctionalInterface
	private interface Scope {
		SettingScope find(CommandCall call) throws RefusedException;
	}

	/** Finds the settings a reset is about. */
	@FunctionalInterface
	private interface Settings {
		List<Setting<?>> find(CommandCall call) throws RefusedException;
	}

	// Settings

	static LiteralArgumentBuilder<CommandSourceStack> settings() {
		return Commands.literal("settings")
			.requires(CommandTools.visible((omen, actor) -> SettingRegistry.pages().stream().anyMatch(page -> omen.settings.canSee(actor, page))))
			.executes(CommandTools.run(SettingCommands::listPages))
			.then(CommandTools.word(PAGE, call -> pages(call).map(SettingPage::id))
				.executes(CommandTools.run(SettingCommands::showPage))
				.then(withEdits(settingArgument(), call -> SettingScope.SERVER)
					.executes(CommandTools.run(SettingCommands::showSetting))
					.then(Commands.literal("role").then(withEdits(CommandTools.role(ROLE), call -> new SettingScope.OfRole(call.role(ROLE)))))
					.then(Commands.literal("player").then(withEdits(CommandTools.player(PLAYER), SettingCommands::otherPlayer)))
					.then(withEdits(Commands.literal("me"), SettingCommands::self))));
	}

	private static SettingScope self(CommandCall call) throws RefusedException {
		return new SettingScope.OfPlayer(call.actor().requirePlayer().getUUID(), call.actor().name());
	}

	private static SettingScope otherPlayer(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		return new SettingScope.OfPlayer(target.id(), target.name());
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> settingArgument() {
		return CommandTools.word(SETTING, call -> {
			SettingPage page = SettingRegistry.page(call.id(PAGE));
			return page == null || !call.omen().settings.canSee(call.actor(), page) ? Stream.empty() : page.settings().stream().map(Setting::key);
		});
	}

	/** Adds set, reset, add and remove after the part of the command that says whose value it is. */
	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withEdits(T parent, Scope scope) {
		return parent
			.then(Commands.literal("set").then(CommandTools.rest(VALUE)
				.suggests(suggestValue(false))
				.executes(CommandTools.admin(call -> set(call, setting(call), scope.find(call), call.text(VALUE))))))
			.then(Commands.literal("add").then(CommandTools.rest(VALUE)
				.suggests(suggestValue(true))
				.executes(CommandTools.admin(call -> changeList(call, setting(call), scope.find(call), true, call.text(VALUE))))))
			.then(Commands.literal("remove").then(CommandTools.rest(VALUE)
				.suggests(suggestValue(true))
				.executes(CommandTools.admin(call -> changeList(call, setting(call), scope.find(call), false, call.text(VALUE))))))
			.then(Commands.literal("reset")
				.executes(CommandTools.admin(call -> resetOne(call, setting(call), scope.find(call)))));
	}

	private static SuggestionProvider<CommandSourceStack> suggestValue(boolean entryOnly) {
		return (context, builder) -> {
			SettingPage page = SettingRegistry.page(context.getArgument(PAGE, String.class));
			Setting<?> setting = page == null ? null : page.setting(context.getArgument(SETTING, String.class));

			if (setting == null) {
				return builder.buildFuture();
			}

			SettingType<?> type = setting.type();

			if (entryOnly) {
				return type instanceof ListType<?> list ? list.entry.suggest(builder) : builder.buildFuture();
			}

			return type.suggest(builder);
		};
	}

	private static Stream<SettingPage> pages(CommandCall call) {
		return SettingRegistry.pages().stream().filter(page -> call.omen().settings.canSee(call.actor(), page));
	}

	private static SettingPage page(CommandCall call) throws RefusedException {
		SettingPage page = SettingRegistry.page(call.id(PAGE));

		if (page == null) {
			throw new RefusedException(Text.tr("setting.unknown_page", "There is no settings page called %s.", call.id(PAGE)));
		}

		if (!call.omen().settings.canSee(call.actor(), page)) {
			throw new RefusedException(Text.tr("setting.hidden_page", "You do not have access to the settings of %s.", page.name()));
		}

		return page;
	}

	private static Setting<?> setting(CommandCall call) throws RefusedException {
		SettingPage page = page(call);
		Setting<?> setting = page.setting(call.id(SETTING));

		if (setting == null) {
			throw new RefusedException(Text.tr("setting.unknown", "%s has no setting called %s.", page.name(), call.id(SETTING)));
		}

		return setting;
	}

	private static void listPages(CommandCall call) {
		call.reply(Text.title(Text.tr("setting.pages", "Settings pages")));
		pages(call).forEach(page -> call.reply(Component.literal("- ")
			.append(Text.clickable(page.name(), "/omen settings " + page.id(), Text.tr("click.type", "Click to type this command")))
			.append(Text.muted(Text.plain(" (" + page.id() + ")")))));
	}

	private static void showPage(CommandCall call) throws RefusedException {
		SettingPage page = page(call);
		call.reply(Text.title(page.name()));

		for (SettingGroup group : page.groups()) {
			if (!group.settings().isEmpty()) {
				call.reply(Component.empty().append(group.name()).append(Text.muted(Text.plain(" (" + group.id() + ")"))));
				group.settings().forEach(setting -> call.reply(describe(call, setting)));
			}
		}
	}

	private static <T> Component describe(CommandCall call, Setting<T> setting) {
		T value = call.omen().settings.get(setting);
		MutableComponent line = Component.literal("  ")
			.append(Text.clickable(setting.name(), command(setting) + " set ", setting.description()))
			.append(Text.muted(Text.plain(" (" + setting.key() + "): ")))
			.append(Text.value(setting.type().format(value)));

		if (call.omen().settings.isChanged(setting, SettingScope.SERVER)) {
			line.append(" ").append(Text.clickable(Text.muted(Text.tr("setting.reset_button", "[reset]")), command(setting) + " reset",
				Text.tr("setting.default", "Default: %s", setting.type().format(setting.defaultValue()))));
		}

		return line;
	}

	private static String command(Setting<?> setting) {
		return "/omen settings " + setting.page().id() + " " + setting.key();
	}

	private static void showSetting(CommandCall call) throws RefusedException {
		showSetting(call, setting(call));
	}

	private static <T> void showSetting(CommandCall call, Setting<T> setting) {
		OmenServer omen = call.omen();
		SettingType<T> type = setting.type();
		call.reply(Text.title(setting.name()));
		call.reply(setting.description());
		call.reply(CommandTools.line(Text.tr("setting.info_type", "Can be"), type.describe()));
		call.reply(CommandTools.line(Text.tr("setting.info_server", "Server"), Text.value(type.format(omen.settings.get(setting)))));
		call.reply(CommandTools.line(Text.tr("setting.info_default", "Default"), Text.value(type.format(setting.defaultValue()))));

		if (setting.adminValue() != null) {
			call.reply(CommandTools.line(Text.tr("setting.info_admins", "Admins"), Text.value(type.format(setting.adminValue()))));
		}

		if (setting.gameWide()) {
			call.reply(Text.muted(Text.tr("setting.info_game_wide", "Changes the game for everyone.")));
			return;
		}

		for (Role role : omen.roles.all()) {
			T value = role.settings.get(setting);

			if (value != null) {
				call.reply(CommandTools.line(Text.tr("setting.info_role", "Role %s", role.displayName()), Text.value(type.format(value))));
			}
		}

		if (call.actor().id() != null) {
			call.reply(CommandTools.line(Text.tr("setting.info_you", "For you"), Text.value(type.format(omen.settings.get(setting, call.actor().id())))));
		}
	}

	private static <T> void set(CommandCall call, Setting<T> setting, SettingScope scope, String text) throws RefusedException {
		apply(call, setting, scope, setting.type().parse(text));
	}

	private static <T> void apply(CommandCall call, Setting<T> setting, SettingScope scope, T value) throws RefusedException {
		call.omen().settings.set(call.actor(), setting, scope, value);
		call.reply(Text.tr("setting.changed", "%s is now %s%s.", setting.name(), Text.value(setting.type().format(value)), scopeText(scope)));
	}

	@SuppressWarnings("unchecked")
	private static <E> void changeList(CommandCall call, Setting<?> setting, SettingScope scope, boolean add, String text) throws RefusedException {
		if (!(setting.type() instanceof ListType<?>)) {
			throw new RefusedException(Text.tr("setting.not_list", "%s is not a list. Use set instead.", setting.name()));
		}

		Setting<List<E>> list = (Setting<List<E>>) setting;
		ListType<E> type = (ListType<E>) list.type();
		List<E> current = call.omen().settings.get(list, scope);
		apply(call, list, scope, add ? type.add(current, text) : type.remove(current, text));
	}

	private static <T> void resetOne(CommandCall call, Setting<T> setting, SettingScope scope) throws RefusedException {
		boolean changed = call.omen().settings.reset(call.actor(), setting, scope);
		Component value = Text.value(setting.type().format(call.omen().settings.get(setting, scope)));
		call.reply(changed
			? Text.tr("setting.reset", "%s was reset%s. It is now %s.", setting.name(), scopeText(scope), value)
			: Text.tr("setting.reset_nothing", "%s was not changed%s. It is %s.", setting.name(), scopeText(scope), value));
	}

	private static Component scopeText(SettingScope scope) {
		return switch (scope) {
			case SettingScope.Server all -> Component.empty();
			case SettingScope.OfRole of -> Text.tr("setting.for_role", " for the role %s", of.role().displayName());
			case SettingScope.OfPlayer of -> Text.tr("setting.for_player", " for %s", of.name());
		};
	}

	// Reset

	static LiteralArgumentBuilder<CommandSourceStack> reset() {
		return Commands.literal("reset")
			.requires(CommandTools.visible((omen, actor) -> SettingRegistry.pages().stream().anyMatch(page -> canReset(omen, actor, page))))
			.then(Commands.literal("setting").then(CommandTools.word(TARGET, call -> resettable(call).flatMap(page -> page.settings().stream()).map(Setting::id))
				.executes(CommandTools.admin(call -> {
					Setting<?> setting = SettingRegistry.setting(call.id(TARGET));
					resetOne(call, orUnknown(setting, call), SettingScope.SERVER);
				}))))
			.then(Commands.literal("group").then(withConfirm(
				CommandTools.word(TARGET, call -> resettable(call).flatMap(page -> page.groups().stream()).filter(group -> !group.settings().isEmpty()).map(SettingGroup::id)),
				call -> orUnknown(SettingRegistry.group(call.id(TARGET)), call).settings())))
			.then(Commands.literal("page").then(withConfirm(
				CommandTools.word(TARGET, call -> resettable(call).map(SettingPage::id)),
				call -> orUnknown(SettingRegistry.page(call.id(TARGET)), call).settings())))
			.then(withConfirm(Commands.literal("all"), call -> SettingRegistry.settings()))
			.then(withConfirm(
				CommandTools.word(TARGET, call -> FeatureRegistry.all().stream().filter(feature -> canReset(call.omen(), call.actor(), feature.page())).map(Feature::id)),
				call -> FeatureRegistry.require(call.id(TARGET)).page().settings()));
	}

	/** For everyone, or only for themselves. */
	private static boolean canReset(OmenServer omen, Actor actor, SettingPage page) {
		return omen.settings.canEdit(actor, page, SettingScope.SERVER)
			|| !actor.isConsole() && omen.settings.canEdit(actor, page, new SettingScope.OfPlayer(actor.requireId(), actor.name()));
	}

	private static Stream<SettingPage> resettable(CommandCall call) {
		return SettingRegistry.pages().stream().filter(page -> canReset(call.omen(), call.actor(), page));
	}

	private static <T> T orUnknown(@Nullable T found, CommandCall call) throws RefusedException {
		if (found == null) {
			throw new RefusedException(Text.tr("setting.unknown_target", "There is nothing called %s to reset.", call.id(TARGET)));
		}

		return found;
	}

	/** Resetting more than one setting asks first. With {@code me}, {@code player} or {@code role}, it is about their own values. */
	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withConfirm(T parent, Settings settings) {
		return withConfirm(parent, settings, call -> SettingScope.SERVER)
			.then(withConfirm(Commands.literal("me"), call -> perPlayer(settings.find(call)), SettingCommands::self))
			.then(Commands.literal("role").then(withConfirm(CommandTools.role(ROLE), call -> perPlayer(settings.find(call)),
				call -> new SettingScope.OfRole(call.role(ROLE)))))
			.then(Commands.literal("player").then(withConfirm(CommandTools.player(PLAYER), call -> perPlayer(settings.find(call)), SettingCommands::otherPlayer)));
	}

	/** Without what is the same for everyone. */
	private static List<Setting<?>> perPlayer(List<Setting<?>> settings) {
		return settings.stream().filter(setting -> !setting.gameWide()).toList();
	}

	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withConfirm(T parent, Settings settings, Scope scope) {
		return parent
			.executes(CommandTools.run(call -> ask(call, settings.find(call), scope.find(call))))
			.then(Commands.literal("confirm").executes(CommandTools.admin(call -> resetMany(call, settings.find(call), scope.find(call)))));
	}

	private static void ask(CommandCall call, List<Setting<?>> settings, SettingScope scope) throws RefusedException {
		for (Setting<?> setting : settings) {
			call.omen().settings.requireAccess(call.actor(), setting, scope);
		}

		List<Setting<?>> changed = settings.stream().filter(setting -> call.omen().settings.isChanged(setting, scope)).toList();

		if (changed.isEmpty()) {
			call.reply(Text.tr("reset.nothing", "Everything here already has its default value."));
			return;
		}

		String input = call.context().getInput();
		String command = (input.startsWith("/") ? input : "/" + input).trim() + " confirm";
		call.reply(Text.tr("reset.ask", "This puts %s changed settings back to their defaults: %s", changed.size(),
			CommandTools.join(changed.stream().map(setting -> Text.value(setting.id())).toList())));
		call.reply(Text.clickable(Text.tr("reset.confirm", "To do it, use %s", Text.value(command)), command, Text.tr("click.type", "Click to type this command")));
	}

	private static void resetMany(CommandCall call, List<Setting<?>> settings, SettingScope scope) throws RefusedException {
		int count = call.omen().settings.reset(call.actor(), settings, scope);
		call.reply(Text.tr("reset.done", "Reset %s settings to their defaults%s.", count, scopeText(scope)));

		if (scope instanceof SettingScope.Server && settings.stream().anyMatch(call.omen().settings::hasOverrides)) {
			call.reply(Text.muted(Text.tr("reset.overrides", "Values that were set for one role or player are kept. Reset those one by one with /omen settings.")));
		}
	}
}
