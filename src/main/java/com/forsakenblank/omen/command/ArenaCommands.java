package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.arena.Arena;
import com.forsakenblank.omen.event.arena.ArenaRule;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.permission.AdminTool;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /omen arena} */
final class ArenaCommands {
	private static final String ARENA = "arena";
	private static final String NAME = "name";
	private static final String CORNER = "corner";
	private static final String POS = "pos";
	private static final String FEATURE = "feature";
	private static final String COLOUR = "colour";
	private static final String EVERYTHING = "all";

	private ArenaCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		LiteralArgumentBuilder<CommandSourceStack> rule = Commands.literal("rule");

		for (ArenaRule one : ArenaRule.values()) {
			rule.then(arena().then(Commands.literal(one.id())
				.then(Commands.literal("on").executes(CommandTools.admin(call -> allow(call, one, true))))
				.then(Commands.literal("off").executes(CommandTools.admin(call -> allow(call, one, false))))));
		}

		return Commands.literal("arena").requires(CommandTools.has(AdminTool.ARENAS))
			.executes(CommandTools.admin(ArenaCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(ArenaCommands::list)))
			.then(Commands.literal("info").then(arena().executes(CommandTools.admin(ArenaCommands::info))))
			.then(Commands.literal("select")
				.executes(CommandTools.run(call -> select(call, !call.omen().arenas.isSelecting(call.actor().requirePlayer()))))
				.then(Commands.literal("on").executes(CommandTools.run(call -> select(call, true))))
				.then(Commands.literal("off").executes(CommandTools.run(call -> select(call, false)))))
			.then(Commands.literal("corner").then(Commands.argument(CORNER, IntegerArgumentType.integer(1, 2))
				.executes(CommandTools.run(call -> corner(call, call.actor().requirePlayer().blockPosition())))
				.then(Commands.argument(POS, BlockPosArgument.blockPos()).executes(CommandTools.run(call -> corner(call, BlockPosArgument.getBlockPos(call.context(), POS)))))))
			.then(Commands.literal("create").then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				Arena arena = call.omen().arenas.create(call.actor(), call.text(NAME));
				call.reply(Text.tr("arena.created", "Created the arena %s. Save its blocks with %s, and change its rules with %s.", Text.value(arena.name()),
					Text.value("/omen arena save " + arena.id()), Text.value("/omen arena rule " + arena.id())));
			}))))
			.then(Commands.literal("area").then(arena().executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.move(call.actor(), arena);
				call.reply(Text.tr("arena.moved", "%s is now %s. Save its blocks again.", Text.value(arena.name()), arena.describeArea()));
			}))))
			.then(Commands.literal("rename").then(arena().then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.rename(call.actor(), arena, call.text(NAME));
				call.reply(Text.tr("arena.renamed", "The arena %s is now shown as %s.", Text.value(arena.id()), Text.value(arena.name())));
			})))))
			.then(Commands.literal("delete").then(arena().executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.delete(call.actor(), arena);
				call.reply(Text.tr("arena.deleted", "Deleted the arena %s. Its blocks stay as they are.", Text.value(arena.name())));
			}))))
			.then(rule)
			.then(Commands.literal("block").then(arena().then(feature().executes(CommandTools.admin(call -> block(call, true))))))
			.then(Commands.literal("unblock").then(arena().then(feature().executes(CommandTools.admin(call -> block(call, false))))))
			.then(Commands.literal("box").then(arena()
				.then(Commands.literal("on").executes(CommandTools.admin(call -> box(call, true))))
				.then(Commands.literal("off").executes(CommandTools.admin(call -> box(call, false))))))
			.then(Commands.literal("colour").then(arena().then(CommandTools.word(COLOUR, call -> Arrays.stream(LifeColour.values()).map(LifeColour::id)).executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.colour(call.actor(), arena, TeamCommands.COLOURS.parse(call.id(COLOUR)));
				call.reply(Text.tr("arena.changed", "Changed %s.", Text.value(arena.name())));
			})))))
			.then(Commands.literal("save").then(arena().executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.saveBlocks(call.actor(), arena);
				call.reply(Text.tr("arena.saving", "Saving %s. You get a message when it is done.", Text.value(arena.name())));
			}))))
			.then(Commands.literal("reset").then(arena().executes(CommandTools.admin(call -> {
				Arena arena = find(call);
				call.omen().arenas.reset(call.actor(), arena);
				call.reply(Text.tr("arena.resetting", "Putting %s back. You get a message when it is done.", Text.value(arena.name())));
			}))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> arena() {
		return CommandTools.word(ARENA, call -> call.omen().arenas.all().stream().map(Arena::id));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> feature() {
		return CommandTools.word(FEATURE, call -> Stream.concat(Stream.of(EVERYTHING), FeatureRegistry.all().stream().map(Feature::id)));
	}

	private static Arena find(CommandCall call) throws RefusedException {
		return call.omen().arenas.require(call.id(ARENA));
	}

	private static void select(CommandCall call, boolean on) throws RefusedException {
		call.reply(call.omen().arenas.setSelecting(call.actor(), on)
			? Text.tr("arena.selecting", "Left click the first corner and right click the second one. Your clicks do nothing else until %s, or until you create the arena.", Text.value("/omen arena select off"))
			: Text.tr("arena.not_selecting", "Your clicks are normal again."));
	}

	private static void corner(CommandCall call, BlockPos pos) throws RefusedException {
		ServerPlayer player = call.actor().requirePlayer();
		int corner = call.number(CORNER);
		call.omen().arenas.select(player, pos, corner == 2);
		call.reply(Text.tr("arena.corner", "Corner %s is at %s.", corner, pos.getX() + " " + pos.getY() + " " + pos.getZ()));
	}

	private static void allow(CommandCall call, ArenaRule rule, boolean allowed) throws RefusedException {
		Arena arena = find(call);
		call.omen().arenas.allow(call.actor(), arena, rule, allowed);
		call.reply(allowed
			? Text.tr("arena.allowed", "%s is allowed in %s now.", rule.displayName(), Text.value(arena.name()))
			: Text.tr("arena.forbidden", "%s is not allowed in %s anymore.", rule.displayName(), Text.value(arena.name())));
	}

	private static void block(CommandCall call, boolean blocked) throws RefusedException {
		Arena arena = find(call);
		Collection<Feature> features = call.id(FEATURE).equals(EVERYTHING) ? List.copyOf(FeatureRegistry.all()) : List.of(FeatureRegistry.require(call.id(FEATURE)));
		call.omen().arenas.block(call.actor(), arena, features, blocked);
		Component what = features.size() == 1 ? features.iterator().next().name() : Text.tr("arena.everything", "Everything");
		call.reply(blocked
			? Text.tr("arena.blocked", "%s does not work in %s anymore.", what, Text.value(arena.name()))
			: Text.tr("arena.unblocked", "%s works in %s again.", what, Text.value(arena.name())));
	}

	private static void box(CommandCall call, boolean shown) throws RefusedException {
		Arena arena = find(call);
		call.omen().arenas.showBox(call.actor(), arena, shown);
		call.reply(Text.tr("arena.changed", "Changed %s.", Text.value(arena.name())));
	}

	private static void list(CommandCall call) {
		if (call.omen().arenas.all().isEmpty()) {
			call.reply(Text.tr("arena.none", "There are no arenas yet. Start with %s.", Text.value("/omen arena select")));
			return;
		}

		call.reply(Text.title(Text.tr("arena.list", "Arenas")));

		for (Arena arena : call.omen().arenas.all()) {
			call.reply(Component.literal("- ")
				.append(Text.clickable(Text.value(arena.name()), "/omen arena info " + arena.id(), Text.tr("click.type", "Click to type this command")))
				.append(Text.muted(Text.plain(" (" + arena.id() + "), " + arena.describeArea()))));
		}
	}

	private static void info(CommandCall call) throws RefusedException {
		Arena arena = find(call);
		call.reply(Text.title(Text.plain(arena.name())));
		call.reply(CommandTools.line(Text.tr("arena.info_area", "Area"), Text.value(arena.describeArea())));

		for (ArenaRule rule : ArenaRule.values()) {
			call.reply(CommandTools.line(rule.displayName(), Text.yesNo(arena.allows(rule))));
		}

		call.reply(CommandTools.line(Text.tr("arena.info_blocked", "Does not work in it"), CommandTools.join(FeatureRegistry.all().stream()
			.filter(feature -> arena.blocked().contains(feature.id())).map(Feature::name).toList())));
		call.reply(CommandTools.line(Text.tr("arena.info_saved", "Saved"), arena.savedAt() == 0
			? Text.muted(Text.tr("arena.never", "never"))
			: Text.value(CommandTimes.show(Instant.ofEpochMilli(arena.savedAt())))));
	}
}
