package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.log.FlagEntry;
import com.forsakenblank.omen.log.PunishmentEntry;
import com.forsakenblank.omen.moderation.CheatFlags;
import com.forsakenblank.omen.moderation.Mute;
import com.forsakenblank.omen.moderation.Punishments;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.LockdownService;
import com.forsakenblank.omen.setting.DurationType;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** Freeze, punishments, cheat flags and the admin chat. */
final class ModerationCommands {
	private static final String PLAYER = "player";
	private static final String TIME = "time";
	private static final String REASON = "reason";
	private static final String MESSAGE = "message";
	private static final String PAGE = "page";
	private static final int PAGE_SIZE = 10;

	private ModerationCommands() {
	}

	// Freeze

	static LiteralArgumentBuilder<CommandSourceStack> freeze() {
		return Commands.literal("freeze").requires(CommandTools.has(AdminTool.FREEZE))
			.executes(CommandTools.admin(ModerationCommands::listFrozen))
			.then(CommandTools.word(PLAYER, call -> Stream.of(
					CommandTools.onlineNames(call),
					call.omen().dummies.all().stream().map(Dummy::name),
					call.omen().freeze.players().values().stream().map(LockdownService.Lock::name)).flatMap(names -> names).distinct())
				.executes(CommandTools.admin(ModerationCommands::freeze))
				.then(Commands.literal("on").executes(CommandTools.admin(ModerationCommands::freeze)))
				.then(Commands.literal("off").executes(CommandTools.admin(call -> {
					NameAndId target = freezable(call);
					call.omen().freeze.unfreeze(call.actor(), target);
					call.reply(Text.tr("freeze.off", "%s can move again.", target.name()));
				}))));
	}

	/** Test dummies can be frozen too, to try it out alone. The UI calls them by their ID. */
	private static NameAndId freezable(CommandCall call) throws RefusedException {
		String typed = call.text(PLAYER);

		for (Dummy dummy : call.omen().dummies.all()) {
			if (dummy.name().equalsIgnoreCase(typed) || dummy.body().getUUID().toString().equalsIgnoreCase(typed)) {
				return new NameAndId(dummy.body().getUUID(), dummy.name());
			}
		}

		return call.player(PLAYER);
	}

	private static void freeze(CommandCall call) throws RefusedException {
		NameAndId target = freezable(call);
		call.omen().freeze.freeze(call.actor(), target);
		call.reply(Text.tr("freeze.on", "%s is frozen. Undo it with %s.", target.name(), Text.value("/omen freeze " + target.name() + " off")));
	}

	private static void listFrozen(CommandCall call) {
		if (call.omen().freeze.players().isEmpty()) {
			call.reply(Text.tr("freeze.nobody", "Nobody is frozen."));
			return;
		}

		call.reply(Text.title(Text.tr("freeze.list", "Frozen players")));
		call.omen().freeze.players().values().forEach(lock ->
			call.reply(Text.tr("lockdown.entry", "%s, by %s since %s", Text.value(lock.name()), lock.by(), CommandTimes.show(lock.since()))));
	}

	// Punishments

	@FunctionalInterface
	private interface Punish {
		void run(CommandCall call, NameAndId target, String reason) throws RefusedException;
	}

	@FunctionalInterface
	private interface PunishFor {
		void run(CommandCall call, NameAndId target, long length, String reason) throws RefusedException;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> tool(String name) {
		return Commands.literal(name).requires(CommandTools.has(AdminTool.PUNISH));
	}

	private static String reason(CommandCall call) throws RefusedException {
		String reason = call.text(REASON).trim();

		if (reason.length() > Punishments.MAX_REASON) {
			throw new RefusedException(Text.tr("punish.long_reason", "A reason can have at most %s letters.", Punishments.MAX_REASON));
		}

		return reason;
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> withReason(Punish action) {
		return CommandTools.rest(REASON).executes(CommandTools.admin(call -> action.run(call, call.player(PLAYER), reason(call))));
	}

	/** With a time and then a reason that can be left out. */
	private static LiteralArgumentBuilder<CommandSourceStack> timed(String name, PunishFor action) {
		return tool(name).then(CommandTools.player(PLAYER)
			.then(CommandTools.word(TIME, call -> Stream.of("1m", "10m", "1h", "1d", "7d", Punishments.FOREVER))
				.executes(CommandTools.admin(call -> action.run(call, call.player(PLAYER), Punishments.time(call.text(TIME)), "")))
				.then(withReason((call, target, reason) -> action.run(call, target, Punishments.time(call.text(TIME)), reason)))));
	}

	static LiteralArgumentBuilder<CommandSourceStack> warn() {
		return tool("warn").then(CommandTools.player(PLAYER).then(withReason((call, target, reason) -> {
			call.omen().punishments.warn(call.actor(), target, reason);
			call.reply(call.omen().server.getPlayerList().getPlayer(target.id()) == null
				? Text.tr("punish.warned_later", "%s gets the warning when they join.", target.name())
				: Text.tr("punish.warned_now", "%s got the warning.", target.name()));
		})));
	}

	static LiteralArgumentBuilder<CommandSourceStack> mute() {
		return timed("mute", (call, target, length, reason) -> {
			call.omen().punishments.mute(call.actor(), target, length, reason);
			call.reply(length == 0
				? Text.tr("punish.now_muted", "%s is muted until someone ends it.", target.name())
				: Text.tr("punish.now_muted_for", "%s is muted for %s.", target.name(), DurationType.text(length)));
		});
	}

	static LiteralArgumentBuilder<CommandSourceStack> unmute() {
		return tool("unmute").then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
			NameAndId target = call.player(PLAYER);
			call.omen().punishments.unmute(call.actor(), target);
			call.reply(Text.tr("punish.unmuted", "%s can chat again.", target.name()));
		})));
	}

	static LiteralArgumentBuilder<CommandSourceStack> kick() {
		Punish kick = (call, target, reason) -> {
			call.omen().punishments.kick(call.actor(), target, reason);
			call.reply(Text.tr("punish.kicked_now", "%s was kicked.", target.name()));
		};
		return tool("kick").then(CommandTools.player(PLAYER)
			.executes(CommandTools.admin(call -> kick.run(call, call.player(PLAYER), "")))
			.then(withReason(kick)));
	}

	static LiteralArgumentBuilder<CommandSourceStack> ban() {
		return timed("ban", (call, target, length, reason) -> {
			call.omen().punishments.ban(call.actor(), target, length, reason);
			call.reply(length == 0
				? Text.tr("punish.now_banned", "%s is banned until someone ends it.", target.name())
				: Text.tr("punish.now_banned_for", "%s is banned for %s.", target.name(), DurationType.text(length)));
		});
	}

	static LiteralArgumentBuilder<CommandSourceStack> unban() {
		return tool("unban").then(CommandTools.word(PLAYER, call -> Stream.of(call.omen().server.getPlayerList().getBans().getUserList()))
			.executes(CommandTools.admin(call -> {
				NameAndId target = call.player(PLAYER);
				call.omen().punishments.unban(call.actor(), target);
				call.reply(Text.tr("punish.unbanned", "%s can join again.", target.name()));
			})));
	}

	static LiteralArgumentBuilder<CommandSourceStack> history() {
		return tool("history")
			.executes(CommandTools.run(call -> showHistory(call, null, 1)))
			.then(Commands.literal("all").then(page().executes(CommandTools.run(call -> showHistory(call, null, call.number(PAGE))))))
			.then(Commands.literal("player").then(CommandTools.player(PLAYER)
				.executes(CommandTools.run(call -> showHistory(call, call.player(PLAYER), 1)))
				.then(page().executes(CommandTools.run(call -> showHistory(call, call.player(PLAYER), call.number(PAGE)))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> page() {
		return Commands.argument(PAGE, IntegerArgumentType.integer(1));
	}

	private static int skip(int page) {
		return (int) Math.min(Integer.MAX_VALUE, (long) (page - 1) * PAGE_SIZE);
	}

	private static void showHistory(CommandCall call, @Nullable NameAndId player, int page) {
		CommandTools.whenRead(call, call.omen().punishments.log.read(player == null ? "" : player.id().toString(), skip(page), PAGE_SIZE + 1),
			Text.tr("punish.log_failed", "The history could not be read. The server log has the details."), entries -> showHistory(call, player, page, entries));
	}

	private static void showHistory(CommandCall call, @Nullable NameAndId player, int page, List<PunishmentEntry> entries) {
		call.reply(Text.title(player == null
			? Text.tr("punish.title", "Punishments, page %s", page)
			: Text.tr("punish.title_player", "Punishments of %s, page %s", player.name(), page)));

		if (player != null && page == 1) {
			Mute mute = call.omen().punishments.mute(player.id());

			if (mute != null) {
				call.reply(mute.until() == 0
					? Text.tr("punish.now_muted", "%s is muted until someone ends it.", player.name())
					: Text.tr("punish.now_muted_for", "%s is muted for %s.", player.name(), DurationType.secondsLeft(Math.max(0, mute.until() - System.currentTimeMillis()))));
			}
		}

		if (entries.isEmpty()) {
			call.reply(Text.muted(Text.tr("punish.nothing", "There is nothing here.")));
		}

		entries.stream().limit(PAGE_SIZE).forEach(entry -> call.reply(Component.empty()
			.append(Text.muted(Text.plain(CommandTimes.show(entry.time()) + " "))).append(Punishments.describe(entry))));
		next(call, entries.size(), "/omen history " + (player == null ? "all " : "player " + player.name() + " ") + (page + 1));
	}

	private static void next(CommandCall call, int found, String command) {
		if (found > PAGE_SIZE) {
			call.reply(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(command))), command, Text.tr("click.type", "Click to type this command")));
		}
	}

	// Cheat flags

	static LiteralArgumentBuilder<CommandSourceStack> flags() {
		return Commands.literal("flags").requires(CommandTools.has(AdminTool.CHEAT_FLAGS))
			.executes(CommandTools.run(call -> showFlags(call, "", 1)))
			.then(Commands.literal("all").then(page().executes(CommandTools.run(call -> showFlags(call, "", call.number(PAGE))))))
			.then(Commands.literal("player").then(CommandTools.player(PLAYER)
				.executes(CommandTools.run(call -> showFlags(call, call.text(PLAYER), 1)))
				.then(page().executes(CommandTools.run(call -> showFlags(call, call.text(PLAYER), call.number(PAGE)))))));
	}

	private static void showFlags(CommandCall call, String player, int page) {
		boolean reveals = call.omen().inspector.reveals(call.actor());
		CommandTools.whenRead(call, call.omen().flags.log.read(player, reveals, skip(page), PAGE_SIZE + 1),
			Text.tr("flag.log_failed", "The flags could not be read. The server log has the details."), entries -> showFlags(call, player, page, reveals, entries));
	}

	private static void showFlags(CommandCall call, String player, int page, boolean reveals, List<FlagEntry> entries) {
		call.reply(Text.title(Text.tr("flag.title", "Cheat flags, page %s", page)));

		if (call.omen().flags.isPaused()) {
			call.reply(Text.muted(Text.tr("flag.paused", "Nobody is flagged right now, because the server is slow.")));
		}

		if (entries.isEmpty()) {
			call.reply(Text.muted(Text.tr("flag.nothing", "Nobody was flagged.")));
		}

		entries.stream().limit(PAGE_SIZE).forEach(entry -> call.reply(Component.empty()
			.append(Text.muted(Text.plain(CommandTimes.show(entry.time()) + " "))).append(CheatFlags.describe(entry, reveals)).append(Text.muted(Text.plain(" (" + entry.place() + ")")))));
		next(call, entries.size(), "/omen flags " + (player.isEmpty() ? "all " : "player " + player + " ") + (page + 1));
	}

	// Admin chat

	static LiteralArgumentBuilder<CommandSourceStack> adminChat(String name) {
		return Commands.literal(name).requires(CommandTools.has(AdminTool.ADMIN_CHAT))
			.executes(CommandTools.run(call -> {
				ServerPlayer player = call.actor().requirePlayer();
				call.reply(call.omen().adminChat.toggle(player)
					? Text.tr("adminchat.on", "Everything you write in chat goes to the admin chat now. Use the same command to stop.")
					: Text.tr("adminchat.off", "What you write in chat goes to everyone again."));
			}))
			.then(CommandTools.rest(MESSAGE).executes(CommandTools.run(call -> call.omen().adminChat.say(call.actor(), call.text(MESSAGE)))));
	}
}
