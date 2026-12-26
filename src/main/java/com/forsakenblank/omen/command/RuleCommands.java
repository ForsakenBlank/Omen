package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.rules.Border;
import com.forsakenblank.omen.rules.BorderStageType;
import com.forsakenblank.omen.rules.RuleSettings;
import com.forsakenblank.omen.rules.tracking.Tracked;
import com.forsakenblank.omen.rules.tracking.Maces;
import com.forsakenblank.omen.setting.DurationType;

import java.time.Instant;
import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.border.WorldBorder;

/** {@code /omen maces}, {@code /omen grace} and {@code /omen border}. The other world rules are only settings. */
final class RuleCommands {
	private static final String MACE = "mace";
	private static final String PAGE = "page";
	private static final String TIME = "time";
	private static final String SIZE = "size";
	private static final String X = "x";
	private static final String Z = "z";
	private static final int PAGE_SIZE = 10;
	/** As far as Minecraft lets the middle of the border go. */
	private static final int FARTHEST = 29999983;

	private RuleCommands() {
	}

	// Maces

	static LiteralArgumentBuilder<CommandSourceStack> maces() {
		return Commands.literal("maces").requires(CommandTools.has(AdminTool.MACES))
			.executes(CommandTools.run(call -> listMaces(call, 1)))
			.then(Commands.literal("list")
				.executes(CommandTools.run(call -> listMaces(call, 1)))
				.then(Commands.argument(PAGE, IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> listMaces(call, call.number(PAGE))))))
			.then(Commands.literal("forget")
				.then(CommandTools.word(MACE, call -> call.omen().maces.all().stream().map(Tracked::shortId)).executes(CommandTools.admin(call -> {
					Tracked mace = call.omen().maces.forget(call.actor(), call.id(MACE));
					call.reply(Text.tr("mace.forgotten", "The mace %s does not count anymore. If it still exists, it counts again when it is seen.", mace.shortId()));
				}))));
	}

	private static void listMaces(CommandCall call, int page) throws RefusedException {
		Maces maces = call.omen().maces;
		List<Tracked> all = List.copyOf(maces.all());
		int limit = maces.limit();
		call.reply(Text.title(limit == 0
			? Text.tr("mace.title", "Maces: %s", all.size())
			: Text.tr("mace.title_limit", "Maces: %s of %s", all.size(), limit)));
		call.reply(Text.muted(note()));

		if (page > 1 && (page - 1) * PAGE_SIZE >= all.size()) {
			throw new RefusedException(Text.tr("mace.no_page", "There is no page %s.", page));
		}

		for (Tracked mace : all.stream().skip((long) (page - 1) * PAGE_SIZE).limit(PAGE_SIZE).toList()) {
			MutableComponent line = Component.empty()
				.append(Text.clickable(Text.value("[" + mace.shortId() + "]"), "/omen maces forget " + mace.shortId(), Text.tr("click.type", "Click to type this command")))
				.append(" ")
				.append(maces.describe(mace));

			if (call.omen().views.showsWhenSeen(call.actor(), mace) && !maces.isSeenNow(mace)) {
				line.append(Text.muted(Text.tr("mace.last_seen", ", last seen %s", CommandTimes.show(Instant.ofEpochMilli(mace.seen())))));
			}

			call.reply(line);
		}

		if (all.size() > page * PAGE_SIZE) {
			String next = "/omen maces list " + (page + 1);
			call.reply(Text.clickable(Text.muted(Text.tr("mace.next", "More: %s", Text.value(next))), next, Text.tr("click.type", "Click to type this command")));
		}
	}

	private static Component note() {
		return Text.tr("mace.note", "Places that are not loaded cannot be searched, so maces in there are shown where they were last seen. Maces from before Omen count once they are seen: when a player has them, or when the place where they are gets loaded.");
	}

	// Grace period

	static LiteralArgumentBuilder<CommandSourceStack> grace() {
		return Commands.literal("grace").requires(CommandTools.has(AdminTool.GRACE))
			.executes(CommandTools.run(call -> call.reply(call.omen().grace.isOn()
				? Text.tr("grace.left", "The grace period goes on for %s.", DurationType.secondsLeft(call.omen().grace.left()))
				: Text.tr("grace.not_on", "There is no grace period right now."))))
			.then(Commands.literal("start")
				.executes(CommandTools.admin(call -> startGrace(call, call.omen().settings.get(RuleSettings.GRACE_TIME))))
				.then(time().executes(CommandTools.admin(call -> startGrace(call, ((DurationType) RuleSettings.GRACE_TIME.type()).parse(call.text(TIME)))))))
			.then(Commands.literal("stop").executes(CommandTools.admin(call -> {
				call.omen().grace.stop(call.actor());
				call.reply(Text.tr("grace.stopped", "The grace period is over."));
			})));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> time() {
		return CommandTools.word(TIME, call -> List.of("30s", "5m", "10m", "1h").stream());
	}

	private static void startGrace(CommandCall call, long time) throws RefusedException {
		call.omen().grace.start(call.actor(), time);
		call.reply(Text.tr("grace.now_on", "Players cannot hurt each other for %s.", DurationType.text(time)));
	}

	// World border

	static LiteralArgumentBuilder<CommandSourceStack> border() {
		return Commands.literal("border").requires(CommandTools.has(AdminTool.BORDER))
			.executes(CommandTools.run(RuleCommands::showBorder))
			.then(Commands.literal("size")
				.then(Commands.argument(SIZE, IntegerArgumentType.integer(BorderStageType.SIZE.min, BorderStageType.SIZE.max))
					.executes(CommandTools.admin(call -> resize(call, 0)))
					.then(time().executes(CommandTools.admin(call -> resize(call, BorderStageType.TIME.parse(call.text(TIME))))))))
			.then(Commands.literal("centre")
				.then(Commands.argument(X, IntegerArgumentType.integer(-FARTHEST, FARTHEST))
					.then(Commands.argument(Z, IntegerArgumentType.integer(-FARTHEST, FARTHEST)).executes(CommandTools.admin(call -> {
						call.omen().border.centre(call.actor(), call.number(X), call.number(Z));
						call.reply(Text.tr("border.centred", "The middle of the world border is at %s %s now.", String.valueOf(call.number(X)), String.valueOf(call.number(Z))));
					})))))
			.then(Commands.literal("start").executes(CommandTools.admin(call -> {
				call.omen().border.start(call.actor());
				call.reply(Text.tr("border.started", "Started %s stages. The first one begins in %s.", call.omen().border.total(), DurationType.secondsLeft(call.omen().border.untilNext())));
			})))
			.then(Commands.literal("stop").executes(CommandTools.admin(call -> {
				call.omen().border.stop(call.actor());
				call.reply(Text.tr("border.stopped", "The world border stays like it is now."));
			})));
	}

	private static void resize(CommandCall call, long time) throws RefusedException {
		int size = call.number(SIZE);
		call.omen().border.size(call.actor(), size, time);
		call.reply(time == 0
			? Text.tr("border.changed", "The world border is %s blocks wide now.", size)
			: Text.tr("border.changing", "The world border goes to %s blocks in %s.", size, DurationType.text(time)));
	}

	private static void showBorder(CommandCall call) {
		Border border = call.omen().border;
		WorldBorder main = border.main();
		call.reply(Text.title(Text.tr("border.title", "World border")));
		call.reply(CommandTools.line(Text.tr("border.size", "Size"), Text.value(String.valueOf(Math.round(main.getSize())))));
		call.reply(CommandTools.line(Text.tr("border.centre", "Middle"), Text.value(Math.round(main.getCenterX()) + " " + Math.round(main.getCenterZ()))));

		if (border.movingFor() > 0) {
			call.reply(Text.tr("border.moving", "Goes to %s blocks in %s.", Math.round(main.getLerpTarget()), DurationType.secondsLeft(border.movingFor())));
		}

		if (border.isRunning()) {
			call.reply(Text.tr("border.stage", "Stage %s of %s.", border.stage(), border.total()));

			if (border.untilNext() > 0) {
				call.reply(Text.tr("border.next", "The next stage starts in %s.", DurationType.secondsLeft(border.untilNext())));
			}
		}
	}
}
