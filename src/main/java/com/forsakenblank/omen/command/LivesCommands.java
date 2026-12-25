package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.lives.LifeTexts;
import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.lives.LivesSettings;
import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.log.LifeLog;
import com.forsakenblank.omen.net.GiftPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import org.jspecify.annotations.Nullable;

/** {@code /omen lives} and {@code /omen gift}, which is also {@code /gift}. */
final class LivesCommands {
	private static final String PLAYER = "player";
	private static final String AMOUNT = "amount";
	private static final String PAGE = "page";
	private static final String ENTRY = "entry";
	private static final int PAGE_SIZE = 10;

	private LivesCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> lives() {
		return Commands.literal("lives")
			.executes(CommandTools.run(LivesCommands::own))
			.then(Commands.literal("get").requires(CommandTools.has(AdminTool.LIVES))
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
					NameAndId target = call.player(PLAYER);
					call.reply(Text.tr("lives.of", "%s has %s lives.", target.name(), Text.value(String.valueOf(call.omen().lives.lives(target.id())))));
				}))))
			.then(change("give", 1))
			.then(change("take", 1))
			.then(change("set", 0))
			.then(Commands.literal("reset").requires(CommandTools.has(AdminTool.LIVES))
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
					NameAndId target = call.player(PLAYER);
					call.omen().lives.reset(call.actor(), target);
					call.reply(Text.tr("lives.reset", "%s is back to the starting lives and normal hearts.", target.name()));
				}))))
			.then(Commands.literal("log").requires(CommandTools.visible((omen, actor) -> omen.permissions.allowed(actor, AdminTool.LIVES.node())
					|| omen.permissions.allowed(actor, AdminTool.REVEAL.node())))
				.executes(CommandTools.run(call -> showLog(call, null, 1)))
				.then(Commands.argument(PAGE, IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> showLog(call, null, call.number(PAGE)))))
				.then(Commands.literal("player").then(CommandTools.player(PLAYER)
					.executes(CommandTools.run(call -> showLog(call, call.text(PLAYER), 1)))
					.then(Commands.argument(PAGE, IntegerArgumentType.integer(1)).executes(CommandTools.run(call -> showLog(call, call.text(PLAYER), call.number(PAGE))))))))
			.then(Commands.literal("undo").requires(CommandTools.has(AdminTool.LIVES))
				.then(Commands.argument(ENTRY, com.mojang.brigadier.arguments.StringArgumentType.word()).executes(CommandTools.admin(call -> find(call, line -> {
					call.omen().lives.undo(call.actor(), line);
					call.reply(Text.tr("lives.undone", "Undone: %s", LifeTexts.describe(line.entry())));
				})))))
			.then(Commands.literal("reveal").requires(CommandTools.has(AdminTool.REVEAL))
				.then(Commands.argument(ENTRY, com.mojang.brigadier.arguments.StringArgumentType.word()).executes(CommandTools.admin(call -> find(call, line -> {
					LifeEntry entry = line.entry();
					call.reply(LifeTexts.hidden(entry) ? LifeTexts.reveal(entry) : Text.tr("lives.not_hidden", "Nobody in that entry was hidden or disguised."));
				})))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> change(String word, int least) {
		return Commands.literal(word).requires(CommandTools.has(AdminTool.LIVES))
			.then(CommandTools.player(PLAYER)
				.then(Commands.argument(AMOUNT, IntegerArgumentType.integer(least, LivesSettings.MOST_LIVES)).executes(CommandTools.admin(call -> {
					NameAndId target = call.player(PLAYER);
					LivesService lives = call.omen().lives;
					int amount = call.number(AMOUNT);

					switch (word) {
						case "give" -> lives.give(call.actor(), target, amount);
						case "take" -> lives.take(call.actor(), target, amount);
						default -> lives.set(call.actor(), target, amount);
					}

					call.reply(Text.tr("lives.now", "%s has %s lives now.", target.name(), Text.value(String.valueOf(lives.lives(target.id())))));
				}))));
	}

	private static void own(CommandCall call) throws RefusedException {
		ServerPlayer player = call.actor().requirePlayer();

		if (!call.omen().lives.enabled()) {
			throw new RefusedException(Text.tr("lives.off", "Lives are switched off."));
		}

		call.reply(Text.tr("lives.left", "You have %s lives left.", call.omen().lives.lives(player.getUUID())));
	}

	@FunctionalInterface
	private interface Found {
		void run(LifeLog.Line line) throws RefusedException;
	}

	private static void find(CommandCall call, Found then) {
		CommandTools.whenRead(call, call.omen().lives.log.find(call.id(ENTRY)), failed(), line -> {
			if (line == null) {
				throw new RefusedException(Text.tr("lives.no_entry", "There is no entry with the ID %s.", call.text(ENTRY)));
			}

			then.run(line);
		});
	}

	private static Component failed() {
		return Text.tr("lives.log_failed", "The life log could not be read. The server log has the details.");
	}

	private static void showLog(CommandCall call, @Nullable String player, int page) {
		int skip = (int) Math.min(Integer.MAX_VALUE, (long) (page - 1) * PAGE_SIZE);
		CommandTools.whenRead(call, call.omen().lives.log.read(entry -> player == null || about(entry, player), skip, PAGE_SIZE + 1), failed(),
			lines -> showLog(call, player, page, lines));
	}

	/** Searching for a real name must not find entries where that person was hidden. */
	static boolean about(LifeEntry entry, String name) {
		return entry.target().shown().equalsIgnoreCase(name) || entry.cause().shown().equalsIgnoreCase(name);
	}

	private static void showLog(CommandCall call, @Nullable String player, int page, List<LifeLog.Line> lines) {
		if (lines.isEmpty()) {
			call.reply(page == 1 ? Text.tr("lives.log_empty", "There is nothing in the life log.") : Text.tr("lives.no_page", "The life log has no page %s.", page));
			return;
		}

		call.reply(Text.title(Text.tr("lives.log_title", "Life and health log, page %s", page)));
		lines.stream().limit(PAGE_SIZE).forEach(line -> {
			LifeEntry entry = line.entry();
			MutableComponent text = Component.empty()
				.append(Text.muted(Text.plain(CommandTimes.show(entry.time()) + " ")))
				.append(Text.clickable(Text.value("[" + entry.id() + "]"), "/omen lives undo " + entry.id(), Text.tr("click.type", "Click to type this command")))
				.append(" ")
				.append(LifeTexts.describe(entry));

			if (line.undone()) {
				text.append(Text.muted(Text.tr("lives.was_undone", " (undone)")));
			}

			call.reply(text);
		});

		if (lines.size() > PAGE_SIZE) {
			String next = "/omen lives log " + (player == null ? "" : "player " + player + " ") + (page + 1);
			call.reply(Text.clickable(Text.muted(Text.tr("audit.next", "Older entries: %s", Text.value(next))), next, Text.tr("click.type", "Click to type this command")));
		}
	}

	/** Without "confirm" it asks first: with a popup for players with Omen, and with something to click for others. */
	static LiteralArgumentBuilder<CommandSourceStack> gift(String name) {
		return Commands.literal(name)
			.then(CommandTools.player(PLAYER)
				.executes(CommandTools.run(call -> ask(call)))
				.then(Commands.literal("confirm").executes(CommandTools.run(call -> {
					ServerPlayer giver = call.actor().requirePlayer();
					call.omen().lives.gift(giver, call.omen().lives.recipient(giver, call.text(PLAYER)));
				}))));
	}

	private static void ask(CommandCall call) throws RefusedException {
		ServerPlayer giver = call.actor().requirePlayer();
		String typed = call.text(PLAYER);
		call.omen().lives.requireCanGift(giver, call.omen().lives.recipient(giver, typed));

		if (call.omen().handshake.hasOmen(giver.getUUID())) {
			ServerPlayNetworking.send(giver, new GiftPayload(typed));
			return;
		}

		String command = "/omen gift " + typed + " confirm";
		call.reply(Text.tr("lives.gift_ask", "Give one of your lives to %s?", typed).append(" ")
			.append(Text.tr("lives.gift_yes", "[Yes, give it]").withStyle(style -> style.withColor(0x55FF55).withClickEvent(new ClickEvent.RunCommand(command)))));
	}
}
