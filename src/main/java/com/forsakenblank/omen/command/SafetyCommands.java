package com.forsakenblank.omen.command;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.AuditEntry;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.LockdownService;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** {@code /omen lockdown}, {@code /omen panic} and {@code /omen audit} */
final class SafetyCommands {
	private static final String PLAYER = "player";
	private static final String PAGE = "page";
	private static final int PAGE_SIZE = 10;
	private static final int MAX_SHOWN_LENGTH = 120;

	private SafetyCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> lockdown() {
		return Commands.literal("lockdown").requires(CommandTools.has(AdminTool.LOCKDOWN))
			.executes(CommandTools.admin(SafetyCommands::listLocks))
			.then(Commands.literal("list").executes(CommandTools.admin(SafetyCommands::listLocks)))
			.then(CommandTools.word(PLAYER, call -> Stream.concat(
					CommandTools.onlineNames(call.omen()),
					call.omen().lockdown.locks().values().stream().map(LockdownService.Lock::name)).distinct())
				.executes(CommandTools.admin(SafetyCommands::lock))
				.then(Commands.literal("on").executes(CommandTools.admin(SafetyCommands::lock)))
				.then(Commands.literal("off").executes(CommandTools.admin(SafetyCommands::unlock))));
	}

	private static void lock(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		call.omen().lockdown.lock(call.actor(), target);
		call.reply(Text.tr("lockdown.on", "%s is locked down and cannot use anything in Omen. Undo it with %s.", target.name(), Text.value("/omen lockdown " + target.name() + " off")));
	}

	private static void unlock(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		call.omen().lockdown.unlock(call.actor(), target);
		call.reply(Text.tr("lockdown.off", "%s is no longer locked down.", target.name()));
	}

	private static void listLocks(CommandCall call) {
		if (call.omen().lockdown.locks().isEmpty()) {
			call.reply(Text.tr("lockdown.nobody", "Nobody is locked down."));
			return;
		}

		call.reply(Text.title(Text.tr("lockdown.list", "Locked down players")));
		call.omen().lockdown.locks().values().forEach(lock ->
			call.reply(Text.tr("lockdown.entry", "%s, by %s since %s", Text.value(lock.name()), lock.by(), CommandTimes.show(lock.since()))));
	}

	static LiteralArgumentBuilder<CommandSourceStack> panic() {
		return Commands.literal("panic").requires(CommandTools.has(AdminTool.PANIC))
			.executes(CommandTools.admin(call -> {
				int count = call.omen().lockdown.panic(call.actor(), false);
				call.reply(Text.tr("panic.done", "Turned off %s abilities. Everyone is back to normal.", count));

				if (call.omen().lockdown.isHeld()) {
					call.reply(heldText());
				}
			}))
			.then(Commands.literal("hold").executes(CommandTools.admin(call -> {
				int count = call.omen().lockdown.panic(call.actor(), true);
				call.reply(Text.tr("panic.done", "Turned off %s abilities. Everyone is back to normal.", count));
				call.reply(heldText());
			})))
			.then(Commands.literal("release").executes(CommandTools.admin(call -> {
				call.omen().lockdown.release(call.actor());
				call.reply(Text.tr("panic.released", "Abilities can be used again."));
			})));
	}

	private static Component heldText() {
		return Text.bad(Text.tr("panic.held", "Abilities stay disabled for everyone until you use %s.", Text.value("/omen panic release")));
	}

	static LiteralArgumentBuilder<CommandSourceStack> audit() {
		// Reading the log is not logged, because every look at a page would move the entries on it.
		return Commands.literal("audit").requires(CommandTools.has(AdminTool.AUDIT))
			.executes(CommandTools.run(call -> showAudit(call, null, 1)))
			.then(Commands.argument(PAGE, IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> showAudit(call, null, call.number(PAGE)))))
			.then(Commands.literal("player").then(CommandTools.player(PLAYER)
				.executes(CommandTools.run(call -> showAudit(call, call.text(PLAYER), 1)))
				.then(Commands.argument(PAGE, IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> showAudit(call, call.text(PLAYER), call.number(PAGE)))))));
	}

	private static void showAudit(CommandCall call, @Nullable String player, int page) {
		OmenServer omen = call.omen();
		int skip = (int) Math.min(Integer.MAX_VALUE, (long) (page - 1) * PAGE_SIZE);
		// One more than fits, to know if there is a next page.
		CompletableFuture<List<AuditEntry>> reading = omen.audit.read(player, skip, PAGE_SIZE + 1);
		Runnable answer = omen.console.later(() -> {
			if (reading.isCompletedExceptionally()) {
				Omen.LOGGER.error("Could not read the audit log", reading.exceptionNow());
				CommandCall.fail(call.context().getSource(), Text.tr("audit.failed", "The audit log could not be read. The server log has the details."));
			} else {
				showAudit(call, player, page, reading.join());
			}
		});
		reading.whenComplete((entries, error) -> omen.server.execute(answer));
	}

	private static void showAudit(CommandCall call, @Nullable String player, int page, List<AuditEntry> entries) {
		if (entries.isEmpty()) {
			call.reply(page == 1
				? Text.tr("audit.empty", "There is nothing in the audit log.")
				: Text.tr("audit.no_page", "The audit log has no page %s.", page));
			return;
		}

		call.reply(Text.title(player == null
			? Text.tr("audit.title", "Audit log, page %s", page)
			: Text.tr("audit.title_player", "Audit log of %s, page %s", player, page)));
		entries.stream().limit(PAGE_SIZE).forEach(entry -> call.reply(describe(entry)));

		if (entries.size() > PAGE_SIZE) {
			String next = "/omen audit " + (player == null ? "" : "player " + player + " ") + (page + 1);
			call.reply(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(next))), next, Text.tr("click.type", "Click to type this command")));
		}
	}

	private static Component describe(AuditEntry entry) {
		MutableComponent line = Component.empty()
			.append(Text.muted(Text.plain(CommandTimes.show(entry.time()) + " ")))
			.append(Text.value(entry.actorName()))
			.append(" " + entry.action() + ": " + shorten(entry.target()));

		if (!entry.before().isEmpty() || !entry.after().isEmpty()) {
			line.append(Text.muted(Text.tr("audit.change", " (before: %s, after: %s)", orNothing(entry.before()), orNothing(entry.after()))));
		}

		return line;
	}

	private static String orNothing(String text) {
		return text.isEmpty() ? "nothing" : shorten(text);
	}

	/** Some entries hold a whole role. The file has all of it. */
	private static String shorten(String text) {
		return text.length() <= MAX_SHOWN_LENGTH ? text : text.substring(0, MAX_SHOWN_LENGTH) + "...";
	}
}
