package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.features.dummy.DummyService;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DecimalType;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** {@code /omen dummy} */
final class DummyCommands {
	private static final String NAME = "name";
	private static final String ITEM = "item";
	private static final String HEARTS = "hearts";
	private static final String HITS = "hits";
	private static final String PLAYER = "player";
	private static final Map<String, EquipmentSlot> ARMOUR = Map.of(
		"helmet", EquipmentSlot.HEAD,
		"chestplate", EquipmentSlot.CHEST,
		"leggings", EquipmentSlot.LEGS,
		"boots", EquipmentSlot.FEET);

	private DummyCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext registries) {
		LiteralArgumentBuilder<CommandSourceStack> armour = Commands.literal("armour");
		var dressed = dummy();
		ARMOUR.forEach((word, slot) -> dressed.then(item(Commands.literal(word), registries, slot)));

		return Commands.literal("dummy").requires(CommandTools.has(AdminTool.BOTS))
			.executes(CommandTools.run(DummyCommands::list))
			.then(Commands.literal("list").executes(CommandTools.run(DummyCommands::list)))
			.then(Commands.literal("spawn")
				.executes(CommandTools.admin(call -> spawn(call, "")))
				.then(CommandTools.word(NAME, call -> Stream.empty()).executes(CommandTools.admin(call -> spawn(call, call.text(NAME))))))
			.then(Commands.literal("remove")
				.then(CommandTools.word(NAME, call -> Stream.concat(names(call), Stream.of(DummyService.ALL))).executes(CommandTools.admin(DummyCommands::remove))))
			.then(Commands.literal("health")
				.then(dummy().then(Commands.argument(HEARTS, IntegerArgumentType.integer(DummyService.HEARTS.min, DummyService.HEARTS.max))
					.executes(CommandTools.admin(DummyCommands::health)))))
			.then(armour.then(dressed))
			.then(Commands.literal("hold").then(item(dummy(), registries, EquipmentSlot.MAINHAND)))
			.then(Commands.literal("offhand").then(item(dummy(), registries, EquipmentSlot.OFFHAND)))
			.then(Commands.literal("rate")
				.then(dummy().then(CommandTools.word(HITS, call -> Stream.of("0", "1", "1.6", "4")).executes(CommandTools.admin(DummyCommands::rate)))))
			.then(Commands.literal("follow")
				.then(dummy()
					.then(CommandTools.word(PLAYER, call -> Stream.concat(Stream.of("nobody"), CommandTools.onlineNames(call))).executes(CommandTools.admin(DummyCommands::follow)))))
			.then(Commands.literal("copy")
				.then(dummy().then(CommandTools.player(PLAYER).executes(CommandTools.admin(DummyCommands::copy)))));
	}

	private static Stream<String> names(CommandCall call) {
		return call.omen().dummies.all().stream().map(Dummy::name);
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> dummy() {
		return CommandTools.word(NAME, DummyCommands::names);
	}

	/** Takes an item, or nothing. */
	private static <T extends ArgumentBuilder<CommandSourceStack, T>> ArgumentBuilder<CommandSourceStack, ?> item(ArgumentBuilder<CommandSourceStack, T> parent, CommandBuildContext registries, EquipmentSlot slot) {
		return parent
			.then(Commands.literal("nothing").executes(CommandTools.admin(call -> equip(call, slot, ItemStack.EMPTY))))
			.then(Commands.argument(ITEM, ItemArgument.item(registries)).executes(CommandTools.admin(call -> equip(call, slot, read(call)))));
	}

	private static ItemStack read(CommandCall call) throws RefusedException {
		try {
			return ItemArgument.getItem(call.context(), ITEM).createItemStack(1, false);
		} catch (CommandSyntaxException e) {
			throw new RefusedException(ComponentUtils.fromMessage(e.getRawMessage()));
		}
	}

	private static Dummy find(CommandCall call) throws RefusedException {
		return call.omen().dummies.require(call.text(NAME));
	}

	private static void list(CommandCall call) {
		List<Dummy> dummies = List.copyOf(call.omen().dummies.all());

		if (dummies.isEmpty()) {
			call.reply(Text.tr("dummy.none", "There are no test dummies. Make one with %s.", Text.value("/omen dummy spawn")));
			return;
		}

		call.reply(Text.title(Text.tr("dummy.list", "Test dummies")));
		dummies.forEach(dummy -> call.reply(Text.tr("dummy.entry", "%s: %s hearts, %s hits per second, follows %s", Text.value(dummy.name()), dummy.hearts(),
			DummyService.HITS_PER_SECOND.format(dummy.hitsPerSecond()), dummy.followedName().isEmpty() ? Text.tr("dummy.nobody", "nobody") : Text.plain(dummy.followedName()))));
	}

	private static void spawn(CommandCall call, String name) throws RefusedException {
		CommandSourceStack source = call.context().getSource();
		Dummy dummy = call.omen().dummies.spawn(name, source.getLevel(), source.getPosition(), source.getRotation().y);
		call.reply(Text.tr("dummy.spawned", "%s is here. It comes back when it runs out of health.", Text.value(dummy.name())));
	}

	private static void remove(CommandCall call) throws RefusedException {
		if (call.id(NAME).equals(DummyService.ALL)) {
			int count = call.omen().dummies.all().size();
			call.omen().dummies.close();
			call.reply(Text.tr("dummy.removed_all", "Removed %s test dummies.", count));
			return;
		}

		Dummy dummy = find(call);
		call.omen().dummies.remove(dummy);
		call.reply(Text.tr("dummy.removed", "Removed %s.", Text.value(dummy.name())));
	}

	private static void health(CommandCall call) throws RefusedException {
		Dummy dummy = find(call);
		call.omen().dummies.setHearts(dummy, call.number(HEARTS));
		call.reply(Text.tr("dummy.health", "%s has %s hearts now.", Text.value(dummy.name()), call.number(HEARTS)));
	}

	private static void equip(CommandCall call, EquipmentSlot slot, ItemStack item) throws RefusedException {
		Dummy dummy = find(call);
		call.omen().dummies.equip(dummy, slot, item);
		Component name = item.isEmpty() ? Text.tr("dummy.nothing", "nothing") : item.getHoverName();
		call.reply(slot.isArmor()
			? Text.tr("dummy.wears", "%s wears %s now.", Text.value(dummy.name()), name)
			: Text.tr("dummy.holds", "%s holds %s now.", Text.value(dummy.name()), name));
	}

	private static void rate(CommandCall call) throws RefusedException {
		Dummy dummy = find(call);
		DecimalType type = DummyService.HITS_PER_SECOND;
		double hits = type.parse(call.text(HITS));
		call.omen().dummies.setHitsPerSecond(dummy, hits);
		call.reply(hits == 0
			? Text.tr("dummy.peaceful", "%s does not hit back now.", Text.value(dummy.name()))
			: Text.tr("dummy.rate", "%s hits back %s times per second now.", Text.value(dummy.name()), type.format(hits)));
	}

	private static void follow(CommandCall call) throws RefusedException {
		Dummy dummy = find(call);

		if (call.id(PLAYER).equals("nobody")) {
			call.omen().dummies.follow(dummy, null);
			call.reply(Text.tr("dummy.stays", "%s stays where it is now.", Text.value(dummy.name())));
			return;
		}

		ServerPlayer player = CommandTools.online(call, PLAYER);
		call.omen().dummies.follow(dummy, player);
		call.reply(Text.tr("dummy.follows", "%s follows %s now.", Text.value(dummy.name()), player.getGameProfile().name()));
	}

	private static void copy(CommandCall call) throws RefusedException {
		Dummy dummy = find(call);
		ServerPlayer player = CommandTools.online(call, PLAYER);
		call.omen().dummies.copyGear(dummy, player);
		call.reply(Text.tr("dummy.copied", "%s has the same gear as %s now.", Text.value(dummy.name()), player.getGameProfile().name()));
	}
}
