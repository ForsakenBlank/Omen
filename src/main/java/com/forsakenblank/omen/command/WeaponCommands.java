package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.items.ItemStore;
import com.forsakenblank.omen.items.SavedItem;
import com.forsakenblank.omen.log.WeaponEntry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.weapon.Arsenal;
import com.forsakenblank.omen.weapon.Weapons;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /omen weapon}. Everything that is the same as for other saved items is in {@link ItemCommands#common}. */
final class WeaponCommands {
	private static final String READY = "ready";
	private static final String NAME = "name";
	private static final String PLAYER = "player";
	private static final String PAGE = "page";
	private static final int PAGE_SIZE = 10;

	private WeaponCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return ItemCommands.common("weapon", AdminTool.WEAPONS, omen -> omen.weapons.saved, "/omen weapon create <ready made one> <name>")
			.then(Commands.literal("create").then(CommandTools.word(READY, call -> Arsenal.READY.stream().map(ItemStore.Ready::id))
				.then(CommandTools.rest(NAME).executes(CommandTools.admin(WeaponCommands::create)))))
			.then(Commands.literal("ceasefire").executes(CommandTools.admin(call -> {
				Weapons.Stopped stopped = call.omen().weapons.ceasefire(call.actor());
				call.reply(Text.tr("weapon.ceasefire", "Stopped %s shots and removed %s explosives.", stopped.strikes(), stopped.explosives()));
			})))
			.then(Commands.literal("log").executes(CommandTools.run(call -> showLog(call, "", 1)))
				.then(Commands.literal("all").then(page().executes(CommandTools.run(call -> showLog(call, "", call.number(PAGE))))))
				.then(Commands.literal("player").then(CommandTools.player(PLAYER)
					.executes(CommandTools.run(call -> showLog(call, call.text(PLAYER), 1)))
					.then(page().executes(CommandTools.run(call -> showLog(call, call.text(PLAYER), call.number(PAGE))))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> page() {
		return Commands.argument(PAGE, IntegerArgumentType.integer(1));
	}

	private static void create(CommandCall call) throws RefusedException {
		String id = call.id(READY);
		ItemStore.Ready ready = Arsenal.READY.stream().filter(one -> one.id().equals(id)).findFirst()
			.orElseThrow(() -> new RefusedException(Text.tr("weapon.no_ready", "There is no ready made weapon called %s.", id)));
		SavedItem weapon = call.omen().weapons.saved.create(call.actor(), ready.kind(), call.text(NAME), ready.fill());
		call.reply(Text.tr("items.created", "Made %s. Give it to someone with %s.", Text.value(weapon.name()), Text.value("/omen weapon give " + weapon.id() + " <who>")));
	}

	private static void showLog(CommandCall call, String player, int page) {
		boolean reveals = call.omen().inspector.reveals(call.actor());
		int skip = (int) Math.min(Integer.MAX_VALUE, (page - 1L) * PAGE_SIZE);
		CommandTools.whenRead(call, call.omen().weapons.log.read(player, reveals, skip, PAGE_SIZE + 1),
			Text.tr("weapon.log_failed", "The log could not be read. The server log has the details."), entries -> showLog(call, player, page, reveals, entries));
	}

	private static void showLog(CommandCall call, String player, int page, boolean reveals, List<WeaponEntry> entries) {
		call.reply(Text.title(Text.tr("weapon.log_title", "Uses of super weapons, page %s", page)));

		if (entries.isEmpty()) {
			call.reply(Text.muted(Text.tr("weapon.log_empty", "Nobody used a super weapon.")));
		}

		entries.stream().limit(PAGE_SIZE).forEach(entry -> call.reply(Component.empty()
			.append(Text.muted(Text.plain(CommandTimes.show(entry.time()) + " "))).append(Weapons.describe(entry, reveals)).append(Text.muted(Text.plain(" (" + entry.place() + ")")))));

		if (entries.size() > PAGE_SIZE) {
			String next = "/omen weapon log " + (player.isEmpty() ? "all " : "player " + player + " ") + (page + 1);
			call.reply(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(next))), next, Text.tr("click.type", "Click to type this command")));
		}
	}
}
