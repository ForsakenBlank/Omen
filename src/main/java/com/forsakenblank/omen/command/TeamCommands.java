package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.event.team.EventTeam;
import com.forsakenblank.omen.event.team.TeamChests;
import com.forsakenblank.omen.lives.LifeColour;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.Arrays;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;

/** {@code /omen team} */
final class TeamCommands {
	private static final String TEAM = "team";
	private static final String PLAYER = "player";
	private static final String NAME = "name";
	private static final String COLOUR = "colour";
	static final ChoiceType<LifeColour> COLOURS = new ChoiceType<>(LifeColour.class);

	private TeamCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("team").requires(CommandTools.has(AdminTool.TEAMS))
			.executes(CommandTools.admin(TeamCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(TeamCommands::list)))
			.then(Commands.literal("create").then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				EventTeam team = call.omen().teams.create(call.actor(), call.text(NAME));
				call.reply(Text.tr("team.created", "Created the team %s. Add players with %s.", team.displayName(), Text.value("/omen team add " + team.id() + " <player>")));
			}))))
			.then(Commands.literal("delete").then(team()
				.executes(CommandTools.admin(call -> delete(call, false)))
				.then(Commands.literal("confirm").executes(CommandTools.admin(call -> delete(call, true))))))
			.then(Commands.literal("rename").then(team().then(CommandTools.rest(NAME).executes(CommandTools.admin(call -> {
				EventTeam team = find(call);
				call.omen().teams.rename(call.actor(), team, call.text(NAME));
				call.reply(Text.tr("team.renamed", "The team %s is now shown as %s.", Text.value(team.id()), team.displayName()));
			})))))
			.then(Commands.literal("colour").then(team().then(CommandTools.word(COLOUR, call -> Arrays.stream(LifeColour.values()).map(LifeColour::id)).executes(CommandTools.admin(call -> {
				EventTeam team = find(call);
				call.omen().teams.colour(call.actor(), team, COLOURS.parse(call.id(COLOUR)));
				call.reply(Text.tr("team.recoloured", "The team is now %s.", team.displayName()));
			})))))
			.then(Commands.literal("friendlyfire").then(team()
				.then(Commands.literal("on").executes(CommandTools.admin(call -> friendlyFire(call, true))))
				.then(Commands.literal("off").executes(CommandTools.admin(call -> friendlyFire(call, false))))))
			.then(Commands.literal("add").then(team().then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
				EventTeam team = find(call);
				NameAndId target = call.player(PLAYER);
				call.omen().teams.add(call.actor(), team, target);
				call.reply(Text.tr("team.added", "%s is in the team %s now.", target.name(), team.displayName()));
			})))))
			.then(Commands.literal("remove").then(CommandTools.word(PLAYER, call -> call.omen().teams.all().stream().flatMap(team -> team.members().values().stream()))
				.executes(CommandTools.admin(call -> {
					NameAndId target = call.player(PLAYER);
					EventTeam team = call.omen().teams.remove(call.actor(), target);
					call.reply(Text.tr("team.removed", "%s is no longer in the team %s.", target.name(), team.displayName()));
				}))))
			.then(Commands.literal("clear").then(team().executes(CommandTools.admin(call -> {
				EventTeam team = find(call);
				call.omen().teams.clear(call.actor(), team);
				call.reply(Text.tr("team.cleared", "The team %s is empty now.", team.displayName()));
			}))))
			.then(Commands.literal("chest").then(team().executes(CommandTools.run(call -> call.omen().teamChests.openAny(call.actor(), find(call))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> team() {
		return CommandTools.word(TEAM, call -> call.omen().teams.all().stream().map(EventTeam::id));
	}

	private static EventTeam find(CommandCall call) throws RefusedException {
		return call.omen().teams.require(call.id(TEAM));
	}

	private static void friendlyFire(CommandCall call, boolean on) throws RefusedException {
		EventTeam team = find(call);
		call.omen().teams.friendlyFire(call.actor(), team, on);
		call.reply(on
			? Text.tr("team.fire_on", "Players in the team %s can hurt each other now.", team.displayName())
			: Text.tr("team.fire_off", "Players in the team %s cannot hurt each other anymore.", team.displayName()));
	}

	private static void delete(CommandCall call, boolean withItems) throws RefusedException {
		EventTeam team = find(call);
		CommandTools.whenRead(call, call.omen().teamChests.delete(call.actor(), team, withItems), TeamChests.failed(), deleted -> {
			if (!deleted) {
				throw new RefusedException(Text.tr("team.not_empty", "There are still items in the chest of %s. Take them out with %s, or delete them too with %s.", team.name(),
					Text.value("/omen team chest " + team.id()), Text.value("/omen team delete " + team.id() + " confirm")));
			}

			call.reply(Text.tr("team.deleted", "Deleted the team %s.", team.displayName()));
		});
	}

	private static void list(CommandCall call) {
		if (call.omen().teams.all().isEmpty()) {
			call.reply(Text.tr("team.nobody", "There are no teams yet. Make one with %s.", Text.value("/omen team create <name>")));
			return;
		}

		call.reply(Text.title(Text.tr("team.list", "Teams")));

		for (EventTeam team : call.omen().teams.all()) {
			call.reply(Component.literal("- ").append(team.displayName()).append(Text.muted(Text.plain(" (" + team.id() + "): ")))
				.append(team.members().isEmpty() ? Text.muted(Text.tr("none", "none")) : Component.literal(String.join(", ", team.members().values())))
				.append(team.friendlyFire() ? Component.empty() : Text.muted(Component.literal(", ").append(Text.tr("team.no_fire", "no friendly fire")))));
		}
	}
}
