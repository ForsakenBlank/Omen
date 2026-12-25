package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.null_army.NullArmy;
import com.forsakenblank.omen.null_army.NullGear;
import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.null_army.NullRank;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.EnchantmentLevelType;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** {@code /omen null} */
final class NullCommands {
	private static final String SOLDIERS = "soldiers";
	private static final String COMMANDERS = "commanders";
	private static final String LEADER = "leader";
	private static final String NAME = "name";
	private static final String ITEM = "item";
	private static final String ENCHANTMENTS = "enchantments";
	private static final String PATTERN = "pattern";
	private static final String COLOUR = "colour";
	private static final String PLAYER = "player";
	private static final String ALL = "all";
	private static final String ME = "me";
	private static final String NOBODY = "nobody";

	private NullCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext registries) {
		LiteralArgumentBuilder<CommandSourceStack> gear = Commands.literal("gear");

		for (NullRank rank : NullRank.values()) {
			gear.then(gear(rank, registries));
		}

		return Commands.literal("null").requires(CommandTools.has(AdminTool.NULL))
			.executes(CommandTools.run(NullCommands::list))
			.then(Commands.literal("list").executes(CommandTools.run(NullCommands::list)))
			.then(Commands.literal("spawn").then(count(SOLDIERS)
				.executes(CommandTools.admin(call -> spawn(call, ownCommanders(call), defaultLeader(call))))
				.then(Commands.literal("auto")
					.executes(CommandTools.admin(call -> spawn(call, ownCommanders(call), defaultLeader(call))))
					.then(leader().executes(CommandTools.admin(call -> spawn(call, ownCommanders(call), leader(call))))))
				.then(count(COMMANDERS)
					.executes(CommandTools.admin(call -> spawn(call, call.number(COMMANDERS), defaultLeader(call))))
					.then(leader().executes(CommandTools.admin(call -> spawn(call, call.number(COMMANDERS), leader(call))))))))
			.then(Commands.literal("remove")
				.then(CommandTools.word(NAME, call -> Stream.concat(Stream.of(ALL), call.omen().army.members().stream().map(NullMember::name))).executes(CommandTools.admin(NullCommands::remove))))
			.then(gear);
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> count(String name) {
		return Commands.argument(name, IntegerArgumentType.integer(0, NullSettings.MOST));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> leader() {
		return CommandTools.word(LEADER, call -> Stream.concat(Stream.of(ME, NOBODY), CommandTools.onlineNames(call)));
	}

	/** How many commanders come along by themselves. */
	private static int ownCommanders(CommandCall call) {
		return call.omen().army.commandersFor(call.number(SOLDIERS));
	}

	// Coming and going

	private static void list(CommandCall call) {
		NullArmy army = call.omen().army;
		int most = call.omen().settings.get(NullSettings.MOST_AT_ONCE);

		if (army.members().isEmpty()) {
			call.reply(Text.tr("null.nobody_here", "There are no null members. Make some with %s.", Text.value("/omen null spawn 1")));
			return;
		}

		call.reply(Text.title(Text.tr("null.list", "Null members (%s of %s)", army.members().size(), most)));
		army.members().forEach(member -> call.reply(Text.tr("null.entry", "%s: %s, %s, led by %s", Text.value(member.name()), member.rank().displayName(), member.doing(), leaderName(call, member))));
	}

	private static Component leaderName(CommandCall call, NullMember member) {
		UUID leader = call.omen().army.leaderIdOf(member);
		return leader == null ? Text.tr("null.no_leader", "nobody") : Text.plain(call.omen().players.name(leader));
	}

	/** Whoever types it leads them. Nobody does when that is the console. */
	private static @Nullable ServerPlayer defaultLeader(CommandCall call) {
		return call.actor().player();
	}

	private static @Nullable ServerPlayer leader(CommandCall call) throws RefusedException {
		return switch (call.id(LEADER)) {
			case ME -> call.actor().requirePlayer();
			case NOBODY -> null;
			default -> CommandTools.online(call, LEADER);
		};
	}

	private static void spawn(CommandCall call, int commanders, @Nullable ServerPlayer leader) throws RefusedException {
		CommandSourceStack source = call.context().getSource();
		int soldiers = call.number(SOLDIERS);
		// Someone else gets them where they are.
		boolean there = leader != null && leader != call.actor().player();
		NullArmy.Called called = call.omen().army.spawn(call.actor(), soldiers, commanders, leader, there ? leader.level() : source.getLevel(), there ? leader.position() : source.getPosition());

		call.reply(leader == null
			? Text.tr("null.spawned_alone", "Soldiers: %s, commanders: %s. Nobody leads them, so they stay there and fight whoever attacks them.", called.soldiers(), called.commanders())
			: Text.tr("null.spawned", "Soldiers: %s, commanders: %s. They follow %s and fight whoever their leader attacks.", called.soldiers(), called.commanders(), leader.getGameProfile().name()));

		if (called.soldiers() + called.commanders() < soldiers + commanders) {
			call.reply(Text.muted(Text.tr("null.no_room", "There was no room for more. The settings have how many there can be at once.")));
		}
	}

	private static void remove(CommandCall call) throws RefusedException {
		if (call.id(NAME).equals(ALL)) {
			call.reply(Text.tr("null.removed_all", "Sent away %s null members.", call.omen().army.removeAll(call.actor())));
			return;
		}

		NullMember member = call.omen().army.require(call.text(NAME));
		call.omen().army.remove(call.actor(), member);
		call.reply(Text.tr("null.removed", "Sent away %s.", Text.value(member.name())));
	}

	// Gear

	private static LiteralArgumentBuilder<CommandSourceStack> gear(NullRank rank, CommandBuildContext registries) {
		LiteralArgumentBuilder<CommandSourceStack> result = Commands.literal(rank.id())
			.executes(CommandTools.run(call -> showGear(call, rank)))
			.then(Commands.literal("reset").executes(CommandTools.admin(call -> {
				call.omen().army.gear.reset(call.actor(), rank, null);
				call.reply(Text.tr("null.gear_reset", "%s: the gear is what it was at the start again.", rank.displayName()));
			})))
			.then(Commands.literal("copy")
				.executes(CommandTools.admin(call -> copy(call, rank, call.actor().requirePlayer())))
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> copy(call, rank, CommandTools.online(call, PLAYER))))));

		for (NullGear.Slot slot : NullGear.Slot.values()) {
			result.then(Commands.literal(slot.id())
				.then(Commands.literal("item").then(Commands.argument(ITEM, ItemArgument.item(registries)).executes(CommandTools.admin(call -> {
					ItemStack stack = readItem(call);

					// Written with components, it is meant to be exactly like that.
					if (stack.getComponentsPatch().isEmpty()) {
						call.omen().army.gear.setItem(call.actor(), rank, slot, stack.getItem());
					} else {
						call.omen().army.gear.setStack(call.actor(), rank, slot, stack);
					}

					showSlot(call, rank, slot);
				}))))
				.then(Commands.literal("hand").executes(CommandTools.admin(call -> {
					ItemStack held = call.actor().requirePlayer().getMainHandItem();

					if (held.isEmpty()) {
						throw new RefusedException(Text.tr("null.empty_hand", "Hold the item that they should have."));
					}

					call.omen().army.gear.setStack(call.actor(), rank, slot, held);
					showSlot(call, rank, slot);
				})))
				.then(Commands.literal("nothing").executes(CommandTools.admin(call -> {
					call.omen().army.gear.setStack(call.actor(), rank, slot, ItemStack.EMPTY);
					showSlot(call, rank, slot);
				})))
				.then(Commands.literal("enchant").then(CommandTools.rest(ENCHANTMENTS).executes(CommandTools.admin(call -> {
					call.omen().army.gear.setEnchantments(call.actor(), rank, slot, EnchantmentLevelType.LIST.parse(call.text(ENCHANTMENTS)));
					showSlot(call, rank, slot);
				}))))
				.then(Commands.literal("trim")
					.then(Commands.literal("none").executes(CommandTools.admin(call -> {
						call.omen().army.gear.setTrim(call.actor(), rank, slot, null, null);
						showSlot(call, rank, slot);
					})))
					.then(registryEntry(PATTERN, Registries.TRIM_PATTERN).then(registryEntry(COLOUR, Registries.TRIM_MATERIAL).executes(CommandTools.admin(call -> {
						call.omen().army.gear.setTrim(call.actor(), rank, slot, call.context().getArgument(PATTERN, Identifier.class), call.context().getArgument(COLOUR, Identifier.class));
						showSlot(call, rank, slot);
					})))))
				.then(Commands.literal("reset").executes(CommandTools.admin(call -> {
					call.omen().army.gear.reset(call.actor(), rank, slot);
					showSlot(call, rank, slot);
				}))));
		}

		return result;
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Identifier> registryEntry(String name, ResourceKey<? extends Registry<?>> registry) {
		return Commands.argument(name, IdentifierArgument.id())
			.suggests(CommandTools.suggest(call -> call.omen().server.registryAccess().lookupOrThrow(registry).keySet().stream().map(Identifier::getPath)));
	}

	private static ItemStack readItem(CommandCall call) throws RefusedException {
		try {
			return ItemArgument.getItem(call.context(), ITEM).createItemStack(1, false);
		} catch (CommandSyntaxException e) {
			throw new RefusedException(ComponentUtils.fromMessage(e.getRawMessage()));
		}
	}

	private static void copy(CommandCall call, NullRank rank, ServerPlayer from) throws RefusedException {
		call.omen().army.gear.copy(call.actor(), rank, from);
		call.reply(Text.tr("null.gear_copied", "%s: the gear is the same as that of %s now.", rank.displayName(), from.getGameProfile().name()));
	}

	private static void showGear(CommandCall call, NullRank rank) {
		call.reply(Text.title(Text.tr("null.gear_of", "Gear: %s", rank.displayName())));
		List.of(NullGear.Slot.values()).forEach(slot -> showSlot(call, rank, slot));
	}

	private static void showSlot(CommandCall call, NullRank rank, NullGear.Slot slot) {
		ItemStack stack = call.omen().army.gear.get(rank, slot);
		// Pointing at the name shows everything about it, also without Omen.
		call.reply(CommandTools.line(slot.displayName(), stack.isEmpty() ? Text.tr("dummy.nothing", "nothing") : stack.getDisplayName()));
	}
}
