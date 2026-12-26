package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.Audience;
import com.forsakenblank.omen.items.OmenItems;
import com.forsakenblank.omen.null_army.NullArmy;
import com.forsakenblank.omen.null_army.NullArrival;
import com.forsakenblank.omen.null_army.NullGear;
import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.null_army.NullOrder;
import com.forsakenblank.omen.null_army.NullRaid;
import com.forsakenblank.omen.null_army.NullRank;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.null_army.NullShape;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.ChoiceType;
import com.forsakenblank.omen.setting.DurationType;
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
	private static final String SHAPE = "shape";
	private static final String WHO = "who";
	private static final String WAVES = "waves";
	private static final String TIME = "time";
	private static final String ARRIVAL = "arrival";
	/** Where whoever types it stands. */
	private static final String HERE = "here";
	private static final int MOST_WAVES = 50;
	private static final ChoiceType<NullShape> SHAPES = new ChoiceType<>(NullShape.class);
	private static final ChoiceType<NullArrival> ARRIVALS = new ChoiceType<>(NullArrival.class);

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
			.then(orders())
			.then(Commands.literal("totem").then(CommandTools.player(PLAYER).executes(CommandTools.admin(NullCommands::giveTotem))))
			.then(raid())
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
		ServerPlayer carrier = army.totem.carrier();

		if (carrier != null && call.omen().identity.mayKnow(call.actor().player(), carrier)) {
			call.reply(Text.tr("null.totem.carrier", "%s carries the Totem of Null.", carrier.getGameProfile().name()));
		}

		if (army.raid() != null) {
			call.reply(army.raid().describe());
		}

		army.members().forEach(member -> call.reply(Text.tr("null.entry", "%s: %s, %s, led by %s", Text.value(member.name()), member.rank().displayName(), member.doing(), leaderName(call, member))));
	}

	private static Component leaderName(CommandCall call, NullMember member) {
		UUID leader = call.omen().army.shownLeader(call.actor().player(), member);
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

	// Orders

	/** Orders for every null member there is, whoever leads them. */
	private static LiteralArgumentBuilder<CommandSourceStack> orders() {
		LiteralArgumentBuilder<CommandSourceStack> result = Commands.literal("order");

		for (NullOrder order : NullOrder.values()) {
			LiteralArgumentBuilder<CommandSourceStack> one = Commands.literal(order.id());
			result.then(switch (order) {
				case ATTACK -> one.then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> order(call, order, null, CommandTools.online(call, PLAYER)))));
				case FORMATION -> one.executes(CommandTools.admin(call -> order(call, order, null, null)))
					.then(CommandTools.word(SHAPE, call -> SHAPES.choices.stream().map(NullShape::id)).executes(CommandTools.admin(call -> order(call, order, SHAPES.parse(call.text(SHAPE)), null))));
				default -> one.executes(CommandTools.admin(call -> order(call, order, null, null)));
			});
		}

		return result;
	}

	private static void order(CommandCall call, NullOrder order, @Nullable NullShape shape, @Nullable ServerPlayer target) throws RefusedException {
		int count = call.omen().army.orders.giveAll(call.actor(), order, shape, target);
		call.reply(order == NullOrder.AWAY ? Text.tr("null.removed_all", "Sent away %s null members.", count)
			: Text.tr("null.ordered_all", "%s null members got the order: %s", count, order.displayName()));
	}

	// The totem

	private static void giveTotem(CommandCall call) throws RefusedException {
		ServerPlayer player = CommandTools.online(call, PLAYER);
		call.omen().items.give(player, call.omen().items.saved.requireReady(call.actor(), OmenItems.TOTEM), 1);
		call.omen().audit.record(call.actor(), "null totem", player.getGameProfile().name(), "", "");
		call.reply(Text.tr("null.totem.given", "%s has the newest Totem of Null now. All older ones are dead.", player.getGameProfile().name()));
	}

	// Raids

	private static LiteralArgumentBuilder<CommandSourceStack> raid() {
		return Commands.literal("raid")
			.executes(CommandTools.run(call -> call.reply(call.omen().army.raid() == null ? Text.tr("null.raid.none", "There is no raid right now.") : call.omen().army.raid().describe())))
			.then(Commands.literal("stop").executes(CommandTools.admin(call -> {
				call.omen().army.stopRaid(call.actor());
				call.reply(Text.tr("null.raid.stopped_reply", "Stopped the raid."));
			})))
			.then(Commands.literal("start").then(CommandTools.word(WHO, call -> Stream.concat(Stream.of(HERE), Stream.concat(Audience.groups(call.omen()).map(Audience::text), CommandTools.onlineNames(call))))
				.executes(CommandTools.admin(call -> startRaid(call, 0)))
				.then(Commands.argument(WAVES, IntegerArgumentType.integer(1, MOST_WAVES)).executes(CommandTools.admin(call -> startRaid(call, 1)))
					.then(count(SOLDIERS).executes(CommandTools.admin(call -> startRaid(call, 2)))
						.then(count(COMMANDERS).executes(CommandTools.admin(call -> startRaid(call, 3)))
							.then(CommandTools.word(TIME, call -> Stream.of("0s", "20s", "1m")).executes(CommandTools.admin(call -> startRaid(call, 4)))
								.then(CommandTools.word(ARRIVAL, call -> ARRIVALS.choices.stream().map(NullArrival::id)).executes(CommandTools.admin(call -> startRaid(call, 5))))))))));
	}

	/** @param given how many of the numbers after the target were typed. The others come from the settings */
	private static void startRaid(CommandCall call, int given) throws RefusedException {
		NullRaid.Plan normal = NullRaid.Plan.normal(call.omen());
		NullRaid.Plan plan = new NullRaid.Plan(
			given > 0 ? call.number(WAVES) : normal.waves(),
			given > 1 ? call.number(SOLDIERS) : normal.soldiers(),
			given > 2 ? call.number(COMMANDERS) : normal.commanders(),
			given > 3 ? ((DurationType) NullSettings.RAID_PAUSE.type()).parse(call.text(TIME)) : normal.pause(),
			given > 4 ? ARRIVALS.parse(call.text(ARRIVAL)) : normal.arrival());
		CommandSourceStack source = call.context().getSource();
		boolean here = call.id(WHO).equals(HERE);
		NullRaid.Goal goal = here ? new NullRaid.Goal(null, new NullRaid.Place(source.getLevel(), source.getPosition())) : new NullRaid.Goal(Audience.parse(call.omen(), call.text(WHO)), null);

		if (goal.group() != null && goal.group().players(call.omen()).stream().noneMatch(player -> call.omen().identity.mayKnow(call.actor().player(), player))) {
			// The same as when nobody is here, because this must not tell that someone is hidden.
			throw new RefusedException(Text.tr("items.nobody", "Nobody of them is online."));
		}

		call.omen().army.startRaid(call.actor(), goal, plan);
		call.reply(Text.tr("null.raid.start_reply", "The raid has started: %s waves with %s soldiers and %s commanders each. Stop it with %s.", plan.waves(), plan.soldiers(), plan.commanders(), Text.value("/omen null raid stop")));
		call.reply(Text.muted(Text.tr("null.raid.creative", "Players in creative mode are never attacked.")));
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
