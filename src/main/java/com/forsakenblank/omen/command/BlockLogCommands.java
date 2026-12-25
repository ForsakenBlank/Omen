package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.moderation.blocks.BlockTexts;
import com.forsakenblank.omen.moderation.blocks.Inspector;
import com.forsakenblank.omen.moderation.blocks.LogQuery;
import com.forsakenblank.omen.moderation.blocks.RollbackPlan;
import com.forsakenblank.omen.moderation.blocks.Rollbacks;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** {@code /omen inspect}, {@code /omen blocklog} and {@code /omen rollback} */
final class BlockLogCommands {
	private static final String PLAYER = "player";
	private static final String RADIUS = "radius";
	private static final String TIME = "time";
	private static final String FILTERS = "filters";
	private static final String ROLLBACK = "rollback";
	private static final String X = "x";
	private static final String Y = "y";
	private static final String Z = "z";
	private static final int PAGE_SIZE = 10;
	private static final int FARTHEST = 30000000;
	private static final int DEEPEST = -2048;
	private static final int HIGHEST = 2047;
	private static final DurationType ROLLBACK_TIME = new DurationType(1000, 365L * 24 * 60 * 60 * 1000);

	private BlockLogCommands() {
	}

	// Looking things up

	static LiteralArgumentBuilder<CommandSourceStack> inspect() {
		return Commands.literal("inspect").requires(CommandTools.has(AdminTool.BLOCK_LOG))
			.executes(CommandTools.run(call -> inspect(call, !call.omen().inspector.isOn(call.actor().requirePlayer()))))
			.then(Commands.literal("on").executes(CommandTools.run(call -> inspect(call, true))))
			.then(Commands.literal("off").executes(CommandTools.run(call -> inspect(call, false))));
	}

	private static void inspect(CommandCall call, boolean on) throws RefusedException {
		ServerPlayer player = call.actor().requirePlayer();
		call.omen().inspector.set(player, on);
		call.reply(on
			? Text.tr("blocklog.inspect_on", "Inspect mode is on. Click on a block to see what happened to it. Sneak and click to see what happened to the free place in front of it. Your clicks change nothing until you switch it off.")
			: Text.tr("blocklog.inspect_off", "Inspect mode is off."));
	}

	static LiteralArgumentBuilder<CommandSourceStack> blockLog() {
		return Commands.literal("blocklog").requires(CommandTools.has(AdminTool.BLOCK_LOG))
			.then(Commands.literal("at")
				.then(Commands.argument(X, IntegerArgumentType.integer(-FARTHEST, FARTHEST))
					.then(Commands.argument(Y, IntegerArgumentType.integer(DEEPEST, HIGHEST))
						.then(Commands.argument(Z, IntegerArgumentType.integer(-FARTHEST, FARTHEST))
							.executes(CommandTools.run(call -> show(call, at(call), "")))
							.then(filters().executes(CommandTools.run(call -> show(call, at(call), call.text(FILTERS)))))))))
			.then(Commands.literal("near")
				.then(radius()
					.executes(CommandTools.run(call -> show(call, near(call), "")))
					.then(filters().executes(CommandTools.run(call -> show(call, near(call), call.text(FILTERS)))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> radius() {
		return Commands.argument(RADIUS, IntegerArgumentType.integer(0, ModerationSettings.WIDEST));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> filters() {
		return CommandTools.rest(FILTERS).suggests(CommandTools.suggest(call -> Stream.concat(
			Stream.of("time:10m", "time:1h", "time:1d", "page:2"),
			CommandTools.onlineNames(call).map(name -> "player:" + name))));
	}

	/** The dimension and place of the command, so that {@code /execute} works for the console too. */
	private static LogQuery at(CommandCall call) {
		return new LogQuery(call.context().getSource().getLevel().dimension(), new BlockPos(call.number(X), call.number(Y), call.number(Z)), LogQuery.ONLY_BLOCK, "", 0);
	}

	private static LogQuery near(CommandCall call) {
		return new LogQuery(call.context().getSource().getLevel().dimension(), BlockPos.containing(call.context().getSource().getPosition()), call.number(RADIUS), "", 0);
	}

	/** Reads filters such as {@code player:Steve time:1h page:2} in any order. */
	private static void show(CommandCall call, LogQuery place, String filters) throws RefusedException {
		String player = "";
		long time = 0;
		int page = 1;

		for (String filter : filters.trim().split(" +")) {
			int colon = filter.indexOf(':');
			String value = filter.substring(colon + 1);

			switch (colon < 0 ? filter : filter.substring(0, colon).toLowerCase(Locale.ROOT)) {
				case "" -> {
				}
				case "player" -> player = value;
				case "time" -> time = LogQuery.TIME.parse(value);
				case "page" -> {
					if (!value.matches("[1-9]\\d{0,5}")) {
						throw badFilter(filter);
					}

					page = Integer.parseInt(value);
				}
				default -> throw badFilter(filter);
			}
		}

		LogQuery query = place.with(player, time);
		int shown = page;
		boolean reveals = call.omen().inspector.reveals(call.actor());
		CommandTools.whenRead(call, call.omen().inspector.find(query, reveals, (page - 1) * PAGE_SIZE, PAGE_SIZE + 1), Inspector.failed(),
			entries -> show(call, query, shown, reveals, entries));
	}

	private static RefusedException badFilter(String filter) {
		return new RefusedException(Text.tr("blocklog.bad_filter", "\"%s\" does not work here. Use player:<name>, time:<time> and page:<number>.", filter));
	}

	private static void show(CommandCall call, LogQuery query, int page, boolean reveals, List<BlockEntry> entries) {
		call.reply(Text.title(Text.tr("blocklog.list", "Block and chest logs, page %s", page)));

		if (entries.isEmpty()) {
			call.reply(Text.muted(Inspector.nothing()));
		}

		for (BlockEntry entry : entries.stream().limit(PAGE_SIZE).toList()) {
			call.reply(Component.empty()
				.append(Text.muted(Text.plain(Inspector.ago(entry.time()) + " ")))
				.append(BlockTexts.describe(entry, reveals))
				.append(Text.muted(Text.plain(" (" + place(entry.pos()) + ")"))));
		}

		if (entries.size() > PAGE_SIZE) {
			String more = "/omen blocklog " + (query.radius() == LogQuery.ONLY_BLOCK ? "at " + place(query.pos()) : "near " + query.radius())
				+ (query.player().isEmpty() ? "" : " player:" + query.player())
				+ (query.time() == 0 ? "" : " time:" + DurationType.text(query.time()))
				+ " page:" + (page + 1);
			call.reply(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(more))), more, Text.tr("click.type", "Click to type this command")));
		}
	}

	private static String place(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	// Rollback

	static LiteralArgumentBuilder<CommandSourceStack> rollback() {
		return Commands.literal("rollback").requires(CommandTools.has(AdminTool.ROLLBACK))
			.executes(CommandTools.run(BlockLogCommands::listRollbacks))
			.then(Commands.literal("count")
				.then(CommandTools.player(PLAYER)
					.then(radius()
						.then(CommandTools.word(TIME, call -> Stream.of("10m", "1h", "1d", "7d")).executes(CommandTools.run(BlockLogCommands::count))))))
			.then(Commands.literal("confirm").executes(CommandTools.admin(call -> {
				call.omen().rollbacks.confirm(call.actor());
				call.reply(Text.tr("rollback.started", "The rollback started. You get a message when it is done."));
			})))
			.then(Commands.literal("cancel").executes(CommandTools.run(call -> {
				call.omen().rollbacks.cancel(call.actor());
				call.reply(Text.tr("rollback.cancelled", "Nothing was rolled back."));
			})))
			.then(Commands.literal("undo")
				.executes(CommandTools.run(call -> undo(call, "")))
				.then(CommandTools.word(ROLLBACK, call -> call.omen().rollbacks.past().stream().filter(past -> !past.undone()).map(Rollbacks.Past::id))
					.executes(CommandTools.run(call -> undo(call, call.id(ROLLBACK))))));
	}

	private static void count(CommandCall call) throws RefusedException {
		NameAndId target = call.player(PLAYER);
		CommandSourceStack source = call.context().getSource();
		CommandTools.whenRead(call, call.omen().rollbacks.count(call.actor(), target, source.getLevel(), BlockPos.containing(source.getPosition()),
			call.number(RADIUS), ROLLBACK_TIME.parse(call.text(TIME))), Inspector.failed(), plan -> offer(call, plan));
	}

	private static void offer(CommandCall call, RollbackPlan plan) {
		call.omen().rollbacks.offer(call.actor(), plan);
		call.reply(Rollbacks.describe(plan));

		if (plan.skipped() > 0) {
			call.reply(Text.muted(Rollbacks.describeSkipped(plan)));
		}

		call.reply(plan.isEmpty()
			? Text.muted(Text.tr("rollback.nothing", "There is nothing to roll back."))
			: Text.clickable(Text.tr("rollback.ask", "Roll all of this back with %s. Nothing changed yet.", Text.value("/omen rollback confirm")),
				"/omen rollback confirm", Text.tr("click.type", "Click to type this command")));
	}

	private static void undo(CommandCall call, String id) throws RefusedException {
		CommandTools.whenRead(call, call.omen().rollbacks.undo(call.actor(), id),
			Text.tr("rollback.undo_failed", "That rollback cannot be undone, because its file could not be read. The server log has the details."),
			done -> call.reply(Text.tr("rollback.undo_started", "The rollback is being undone. You get a message when it is done.")));
	}

	private static void listRollbacks(CommandCall call) {
		int progress = call.omen().rollbacks.progress();

		if (progress >= 0) {
			call.reply(Text.tr("rollback.progress", "A rollback is running: %s%% done.", progress));
		}

		if (call.omen().rollbacks.past().isEmpty()) {
			call.reply(Text.muted(Text.tr("rollback.none", "There was no rollback yet. Start with %s.", Text.value("/omen rollback count <player> <radius> <time>"))));
			return;
		}

		call.reply(Text.title(Text.tr("rollback.list", "Rollbacks")));

		for (Rollbacks.Past past : call.omen().rollbacks.past()) {
			Component line = Text.tr("rollback.entry", "%s: %s blocks and %s items of %s, by %s, %s ago", past.id(), past.blocks(), past.items(), past.target().name(), past.by(), Inspector.ago(past.time()));
			call.reply(past.undone()
				? Component.empty().append(line).append(Text.muted(Text.tr("lives.was_undone", " (undone)")))
				: Text.clickable(line, "/omen rollback undo " + past.id(), Text.tr("click.type", "Click to type this command")));
		}
	}
}
