package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.items.AbilityType;
import com.forsakenblank.omen.items.ItemKinds;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.Setting;
import com.forsakenblank.omen.setting.SettingGroup;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * {@code /omen item}. What every file with saved items needs is in {@link #common}, so that another one, such as the super
 * weapons, only adds how a new one is made.
 */
final class ItemCommands {
	private static final String ITEM = "item";
	private static final String NAME = "name";
	private static final String SETTING = "setting";
	private static final String VALUE = "value";
	private static final String ABILITY = "ability";
	private static final String WHO = "who";
	private static final String COUNT = "count";
	private static final int MOST_AT_ONCE = 36;

	private ItemCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return common("item", AdminTool.ITEMS, omen -> omen.items.saved, "/omen item create <ability> <name>")
			.then(Commands.literal("create").then(CommandTools.word(ABILITY, call -> AbilityType.all().map(Feature::id))
				.then(CommandTools.rest(NAME).executes(CommandTools.admin(ItemCommands::create)))));
	}

	/** The commands that are the same for every kind of saved item. */
	static LiteralArgumentBuilder<CommandSourceStack> common(String literal, AdminTool tool, Function<OmenServer, ItemStore> store, String create) {
		return Commands.literal(literal).requires(CommandTools.has(tool))
			.executes(CommandTools.admin(call -> list(call, literal, store.apply(call.omen()), create)))
			.then(Commands.literal("list").executes(CommandTools.admin(call -> list(call, literal, store.apply(call.omen()), create))))
			.then(Commands.literal("info").then(item(store).executes(CommandTools.admin(call -> info(call, literal, find(call, store))))))
			.then(Commands.literal("set").then(item(store).then(setting(store).then(CommandTools.rest(VALUE).suggests(values(store))
				.executes(CommandTools.admin(call -> {
					SavedItem item = find(call, store);
					set(call, store, item, setting(call, item), call.text(VALUE));
				}))))))
			.then(Commands.literal("reset").then(item(store).then(setting(store).executes(CommandTools.admin(call -> {
				SavedItem item = find(call, store);
				reset(call, store, item, setting(call, item));
			})))))
			.then(Commands.literal("copy").then(item(store).then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				SavedItem copy = store.apply(call.omen()).copy(call.actor(), find(call, store), call.text(NAME));
				call.reply(Text.tr("items.copied", "Made the copy %s.", Text.value(copy.id())));
			})))))
			.then(Commands.literal("rename").then(item(store).then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				SavedItem item = find(call, store);
				store.apply(call.omen()).rename(call.actor(), item, call.text(NAME));
				call.reply(Text.tr("items.renamed", "The item %s is now called %s.", Text.value(item.id()), Text.value(item.name())));
			})))))
			.then(Commands.literal("delete").then(item(store).executes(CommandTools.admin(call -> {
				SavedItem item = find(call, store);
				store.apply(call.omen()).delete(call.actor(), item);
				call.reply(Text.tr("items.deleted", "Deleted %s. Items that were made from it do nothing anymore.", Text.value(item.name())));
			}))))
			.then(Commands.literal("give").then(item(store).then(CommandTools.word(WHO, ItemCommands::receivers)
				.executes(CommandTools.admin(call -> give(call, find(call, store), 1, false)))
				.then(count(store, tool)))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> count(Function<OmenServer, ItemStore> store, AdminTool tool) {
		RequiredArgumentBuilder<CommandSourceStack, Integer> count = Commands.argument(COUNT, IntegerArgumentType.integer(1, MOST_AT_ONCE))
			.executes(CommandTools.admin(call -> give(call, find(call, store), call.number(COUNT), false)));
		// SWP-12: every super weapon can also be given as one that breaks after one use.
		return tool != AdminTool.WEAPONS ? count : count.then(Commands.literal("once")
			.executes(CommandTools.admin(call -> give(call, find(call, store), call.number(COUNT), true))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> item(Function<OmenServer, ItemStore> store) {
		return CommandTools.word(ITEM, call -> store.apply(call.omen()).all().stream().map(SavedItem::id));
	}

	private static SavedItem find(CommandCall call, Function<OmenServer, ItemStore> store) throws RefusedException {
		return store.apply(call.omen()).require(call.id(ITEM));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> setting(Function<OmenServer, ItemStore> store) {
		return CommandTools.word(SETTING, call -> {
			SavedItem item = store.apply(call.omen()).get(call.id(ITEM));
			return item == null ? Stream.empty() : item.kind().page().settings().stream().map(Setting::key);
		});
	}

	private static Setting<?> setting(CommandCall call, SavedItem item) throws RefusedException {
		Setting<?> setting = item.kind().page().setting(call.id(SETTING));

		if (setting == null) {
			throw new RefusedException(Text.tr("setting.unknown", "%s has no setting called %s.", item.name(), call.id(SETTING)));
		}

		return setting;
	}

	private static SuggestionProvider<CommandSourceStack> values(Function<OmenServer, ItemStore> store) {
		return (context, builder) -> {
			OmenServer omen = OmenServer.get();
			SavedItem item = omen == null ? null : store.apply(omen).get(context.getArgument(ITEM, String.class));
			Setting<?> setting = item == null ? null : item.kind().page().setting(context.getArgument(SETTING, String.class));

			if (setting == null) {
				return builder.buildFuture();
			}

			return setting == ItemKinds.ABILITY.options ? item.get(ItemKinds.ABILITY.ability).suggestOptions(omen, null, builder) : setting.type().suggest(builder);
		};
	}

	private static Stream<String> receivers(CommandCall call) {
		return Stream.concat(Audience.groups(call.omen()).map(Audience::text), CommandTools.onlineNames(call));
	}

	private static void list(CommandCall call, String literal, ItemStore store, String create) {
		if (store.all().isEmpty()) {
			call.reply(Text.tr("items.none", "There is nothing saved yet. Make one with %s.", Text.value(create)));
			return;
		}

		call.reply(Text.title(store.tool().displayName()));
		store.all().forEach(item -> call.reply(Component.literal("- ")
			.append(Text.clickable(Text.value(item.name()), "/omen " + literal + " info " + item.id(), Text.tr("click.type", "Click to type this command")))
			.append(Text.muted(Text.plain(" (" + item.id() + ") ")))
			.append(item.kind().summary(item))));
	}

	private static void info(CommandCall call, String literal, SavedItem item) {
		call.reply(Text.title(Text.plain(item.name())));

		for (SettingGroup group : item.kind().page().groups()) {
			call.reply(group.name());
			group.settings().forEach(setting -> call.reply(line(literal, item, setting)));
		}
	}

	private static <T> Component line(String literal, SavedItem item, Setting<T> setting) {
		return Component.literal("  ")
			.append(Text.clickable(setting.name(), "/omen " + literal + " set " + item.id() + " " + setting.key() + " ", setting.description()))
			.append(Text.muted(Text.plain(" (" + setting.key() + "): ")))
			.append(Text.value(setting.type().format(item.get(setting))));
	}

	private static void create(CommandCall call) throws RefusedException {
		Ability ability = AbilityType.INSTANCE.parse(call.id(ABILITY));
		SavedItem item = call.omen().items.saved.create(call.actor(), ItemKinds.ABILITY, call.text(NAME), values -> ItemKinds.ABILITY.fill(values, ability));
		call.reply(Text.tr("items.created", "Made %s. Give it to someone with %s.", Text.value(item.name()), Text.value("/omen item give " + item.id() + " <who>")));

		if (ability.options().stream().anyMatch(option -> option.required())) {
			call.reply(Text.tr("items.needs_options", "%s also needs options before it works: %s.", ability.name(), Text.value("/omen item set " + item.id() + " options ")));
		}
	}

	private static <T> void set(CommandCall call, Function<OmenServer, ItemStore> store, SavedItem item, Setting<T> setting, String text) throws RefusedException {
		store.apply(call.omen()).set(call.actor(), item, setting, setting.type().parse(text));
		changed(call, item, setting);
	}

	private static <T> void reset(CommandCall call, Function<OmenServer, ItemStore> store, SavedItem item, Setting<T> setting) throws RefusedException {
		store.apply(call.omen()).set(call.actor(), item, setting, null);
		changed(call, item, setting);
	}

	private static <T> void changed(CommandCall call, SavedItem item, Setting<T> setting) {
		call.reply(Text.tr("items.changed", "%s of %s is now %s.", setting.name(), Text.value(item.name()), Text.value(setting.type().format(item.get(setting)))));
	}

	private static void give(CommandCall call, SavedItem item, int count, boolean once) throws RefusedException {
		List<ServerPlayer> players = Audience.parse(call.omen(), call.text(WHO)).players(call.omen());
		// Whoever types this may not know about everyone, so the answer leaves out who they cannot see.
		List<ServerPlayer> known = players.stream().filter(player -> call.omen().identity.mayKnow(call.actor().player(), player)).toList();

		if (known.isEmpty()) {
			throw new RefusedException(Text.tr("items.nobody", "Nobody of them is online."));
		}

		call.omen().items.requireRoom(item, count * players.size());
		players.forEach(player -> call.omen().items.give(player, item, count, once));
		call.omen().audit.record(call.actor(), "item give", item.id(), "", count + (once ? " for one use to " : " to ") + call.text(WHO));
		@Nullable ServerPlayer only = known.size() == 1 ? known.getFirst() : null;
		call.reply(Text.tr("items.given", "Gave %s x %s to %s.", count, Text.value(item.name()),
			only == null ? Text.tr("items.players", "%s players", known.size()) : Text.plain(only.getGameProfile().name())));
	}
}
