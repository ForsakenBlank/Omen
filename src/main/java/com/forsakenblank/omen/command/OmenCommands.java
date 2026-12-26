package com.forsakenblank.omen.command;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.OpenPayload;
import com.forsakenblank.omen.permission.Role;

import java.util.List;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** {@code /omen} and everything under it. */
public final class OmenCommands {
	private OmenCommands() {
	}

	/** One line of the help. Only shown to people who can use the command. */
	private record HelpLine(LiteralArgumentBuilder<CommandSourceStack> command, String usage, Component description) {
	}

	public static void register() {
		// Runs after other mods, so that it is known which short names are taken.
		Identifier late = Omen.id("late");
		CommandRegistrationCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, late);
		CommandRegistrationCallback.EVENT.register(late, (dispatcher, registries, environment) -> {
			List<HelpLine> lines = List.of(
				new HelpLine(UseCommands.use(), "use <feature> [level] [options]", Text.tr("help.use", "Use an ability, trait or tool")),
				new HelpLine(UseCommands.useFor(), "usefor <player> <feature> [level] [options]", Text.tr("help.usefor", "Use something as another player")),
				new HelpLine(SettingCommands.settings(), "settings [page] [setting] [set, reset, role, player or me]", Text.tr("help.settings", "See and change settings")),
				new HelpLine(SettingCommands.reset(), "reset <feature, setting, group, page or all>", Text.tr("help.reset", "Put settings back to their defaults")),
				new HelpLine(PresetCommands.build(), "preset <list, save, use, update, rename, delete, export or import>", Text.tr("help.preset", "Save all settings under a name, and switch between them")),
				new HelpLine(RoleCommands.build(), "role <list, info, create, delete, rename, colour, move, inherit, add, remove or permission>", Text.tr("help.role", "Manage roles")),
				new HelpLine(AccessCommands.build(), "access <player> [allow, deny, clear or check]", Text.tr("help.access", "Manage the access of one player")),
				new HelpLine(TemporaryCommands.build(), "temp <list, role, give or remove>", Text.tr("help.temp", "Give a role or ability for a while")),
				new HelpLine(LoadoutCommands.build(), "loadout <list, info, create, save, set, unset, rename, delete, apply or undo>", Text.tr("help.loadout", "Save sets of abilities and traits, and give them at once")),
				new HelpLine(PreviewCommands.build(), "preview <player or role>", Text.tr("help.preview", "See the screen as a player or role would")),
				new HelpLine(IdentityCommands.identity(), "identity <player> [name, skin, offlist, hidetag or reset]", Text.tr("help.identity", "See and change the name and looks of one player")),
				new HelpLine(IdentityCommands.seeHidden(), "seehidden [on or off]", Text.tr("help.seehidden", "See cloaked and disguised players as they really are, or not")),
				new HelpLine(DummyCommands.build(registries), "dummy <list, spawn, remove, health, armour, hold, offhand, rate, follow or copy>", Text.tr("help.dummy", "Make test dummies and change them")),
				new HelpLine(LivesCommands.lives(), "lives [get, give, take, set, reset, log, undo or reveal]", Text.tr("help.lives", "See and change lives, and read the life log")),
				new HelpLine(LivesCommands.gift("gift"), "gift <player>", Text.tr("help.gift", "Give one of your lives to another player")),
				new HelpLine(ItemCommands.build(), "item <list, info, create, set, reset, copy, rename, delete or give>", Text.tr("help.item", "Items that use an ability, and giving them to players")),
				new HelpLine(WeaponCommands.build(), "weapon <list, info, create, set, reset, copy, rename, delete, give, ceasefire or log>", Text.tr("help.weapon", "Super weapons, and stopping all of them at once")),
				new HelpLine(NullCommands.build(registries), "null <list, spawn, remove, order, totem, raid or gear>", Text.tr("help.null", "Null members, their orders and what they wear, the Totem of Null, and raids")),
				new HelpLine(MoveCommands.build(), "moves <list, record, stop, cancel, info, try, on, off, set, reset, rename, copy, delete, export or import>", Text.tr("help.moves", "Show null members a move, and choose who of them uses it")),
				new HelpLine(RecipeCommands.build(), "recipe <list, info, create, from-hand, time, xp, limit, reset, on, off or delete>", Text.tr("help.recipe", "New recipes for crafting tables, furnaces, campfires and stonecutters")),
				new HelpLine(RuleCommands.maces(), "maces [list or forget]", Text.tr("help.maces", "See how many maces there are and where they were last seen")),
				new HelpLine(RuleCommands.grace(), "grace [start or stop] [time]", Text.tr("help.grace", "Start and stop a time in which players cannot hurt each other")),
				new HelpLine(RuleCommands.border(), "border [size, centre, start or stop]", Text.tr("help.border", "See and change the world border, and start its stages")),
				new HelpLine(SafetyCommands.lockdown(), "lockdown <player> [off]", Text.tr("help.lockdown", "Stop a player from using anything in Omen")),
				new HelpLine(ModerationCommands.freeze(), "freeze <player> [off]", Text.tr("help.freeze", "Keep a player where they are")),
				new HelpLine(ModerationCommands.warn(), "warn <player> <reason>", Text.tr("help.warn", "Give a player a warning")),
				new HelpLine(ModerationCommands.mute(), "mute <player> <time or forever> [reason]", Text.tr("help.mute", "Stop a player from using chat")),
				new HelpLine(ModerationCommands.unmute(), "unmute <player>", Text.tr("help.unmute", "Let a player use chat again")),
				new HelpLine(ModerationCommands.kick(), "kick <player> [reason]", Text.tr("help.kick", "Kick a player")),
				new HelpLine(ModerationCommands.ban(), "ban <player> <time or forever> [reason]", Text.tr("help.ban", "Ban a player")),
				new HelpLine(ModerationCommands.unban(), "unban <player>", Text.tr("help.unban", "Let a player join again")),
				new HelpLine(ModerationCommands.history(), "history [player <player>]", Text.tr("help.history", "See who was warned, muted, kicked and banned")),
				new HelpLine(BlockLogCommands.inspect(), "inspect [on or off]", Text.tr("help.inspect", "Click on blocks to see what happened to them")),
				new HelpLine(BlockLogCommands.blockLog(), "blocklog <near or at> [player:<name>] [time:<time>]", Text.tr("help.blocklog", "See who changed blocks and took items in an area")),
				new HelpLine(BlockLogCommands.rollback(), "rollback <count, confirm, cancel or undo>", Text.tr("help.rollback", "Undo what one player changed in an area")),
				new HelpLine(ModerationCommands.flags(), "flags [player <player>]", Text.tr("help.flags", "See who did something that is not possible")),
				new HelpLine(ModerationCommands.adminChat("adminchat"), "adminchat [message]", Text.tr("help.adminchat", "Write to the other admins, or switch your chat over to them")),
				new HelpLine(TeamCommands.build(), "team <list, create, delete, rename, colour, friendlyfire, add, remove, clear or chest>", Text.tr("help.team", "Make teams for events, and choose who is in them")),
				new HelpLine(ArenaCommands.build(), "arena <list, info, select, corner, create, area, rename, delete, rule, block, unblock, box, colour, save or reset>", Text.tr("help.arena", "Areas with their own rules that can be put back how they were")),
				new HelpLine(EventCommands.show(), "show <title, bar, countdown, sound or stop>", Text.tr("help.show", "Titles, boss bars, countdowns and sounds for everyone or a group")),
				new HelpLine(EventCommands.score(), "score <on, off, add, take, set, out, in, remove or reset>", Text.tr("help.score", "The sidebar with points and lives")),
				new HelpLine(EventCommands.timer(), "timer <start, add, take, pause, resume or stop>", Text.tr("help.timer", "The time that is left in the sidebar")),
				new HelpLine(EventCommands.draw(), "draw <add, remove, count, colour, text, loadout, start, who or clear>", Text.tr("help.draw", "Give secret roles to random players")),
				new HelpLine(EventCommands.snapshot(), "snapshot <list, save, restore, cancel or delete>", Text.tr("help.snapshot", "Save what players have, and give it back once")),
				new HelpLine(EventCommands.poll(), "poll <start, results or end>", Text.tr("help.poll", "Ask players something")),
				new HelpLine(EventCommands.vote(), "vote <poll> <answer>", Text.tr("help.vote", "Vote in a poll")),
				new HelpLine(EventCommands.myRole(), "myrole", Text.tr("help.myrole", "See your secret role again")),
				new HelpLine(RecallCommands.recall(), "recall accept", Text.tr("help.recall", "Come along to the mark of a teammate")),
				new HelpLine(SafetyCommands.panic(), "panic [hold or release]", Text.tr("help.panic", "Turn off every ability for everyone")),
				new HelpLine(SafetyCommands.audit(), "audit [page], or audit player <player> [page]", Text.tr("help.audit", "See what admins did")));

			var root = Commands.literal("omen").executes(CommandTools.run(call -> open(call, lines)));
			root.then(Commands.literal("help").executes(CommandTools.run(call -> help(call, lines))));
			lines.forEach(line -> root.then(line.command()));
			dispatcher.register(root);
			UseCommands.registerShort(dispatcher);

			if (dispatcher.getRoot().getChild("ac") == null) {
				dispatcher.register(ModerationCommands.adminChat("ac"));
			} else {
				Omen.LOGGER.warn("Another mod already uses /ac. Use /omen adminchat instead.");
			}

			if (dispatcher.getRoot().getChild("gift") == null) {
				dispatcher.register(LivesCommands.gift("gift"));
			} else {
				Omen.LOGGER.warn("Another mod already uses /gift. Use /omen gift instead.");
			}
		});
	}

	/** Opens the Omen screen, or prints help for the console and players without Omen. */
	private static void open(CommandCall call, List<HelpLine> lines) {
		ServerPlayer player = call.actor().player();

		if (player != null && call.omen().handshake.hasOmen(player.getUUID())) {
			ServerPlayNetworking.send(player, OpenPayload.INSTANCE);
		} else {
			help(call, lines);
		}
	}

	private static void help(CommandCall call, List<HelpLine> lines) {
		call.reply(Text.title(Text.tr("help.title", "Omen %s", Omen.version())));

		if (call.omen().permissions.isOwner(call.actor())) {
			call.reply(Text.tr("help.owner", "You are the owner and can use everything."));
		} else {
			call.reply(CommandTools.line(Text.tr("help.roles", "Your roles"),
				CommandTools.join(call.omen().roles.of(call.actor().requireId()).stream().map(Role::displayName).toList())));
		}

		if (!call.actor().isConsole() && call.omen().lockdown.isLocked(call.actor().requireId())) {
			call.reply(Text.bad(Text.tr("feature.locked", "You are locked down and cannot use anything in Omen.")));
			return;
		}

		boolean any = false;

		for (HelpLine line : lines) {
			if (line.command().getRequirement().test(call.context().getSource())) {
				String command = "/omen " + line.usage();
				String start = "/omen " + line.command().getLiteral() + " ";
				call.reply(Text.clickable(Text.value(command), start, Text.tr("click.type", "Click to type this command"))
					.append(Text.muted(Component.literal("  ").append(line.description()))));
				any = true;
			}
		}

		if (!any) {
			call.reply(Text.muted(Text.tr("help.nothing", "You do not have access to anything in Omen yet.")));
		}
	}
}
