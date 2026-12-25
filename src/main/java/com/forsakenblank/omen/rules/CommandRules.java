package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.UUID;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;

import org.jspecify.annotations.Nullable;

/** RUL-16: switches the commands of Minecraft that need an operator on or off, and single commands off. */
public final class CommandRules {
	private final OmenServer omen;

	public CommandRules(OmenServer omen) {
		this.omen = omen;
	}

	// Cheats

	/** What someone in the game may do with the commands of Minecraft. The console is not asked about. */
	public static LevelBasedPermissionSet permissions(NameAndId player, LevelBasedPermissionSet normal) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			return normal;
		}

		return switch (omen.settings.get(RuleSettings.CHEATS_MODE)) {
			case NORMAL -> normal;
			case ON -> omen.server.isSingleplayerOwner(player) ? LevelBasedPermissionSet.OWNER : normal;
			case OFF -> LevelBasedPermissionSet.ALL;
		};
	}

	/** Players' own games know what they may do too, for example for the keys that change the game mode. */
	public void cheatsChanged() {
		PlayerList players = this.omen.server.getPlayerList();
		players.getPlayers().forEach(players::sendPlayerPermissionLevel);
	}

	// Single commands

	/** Everyone gets their list of commands again. */
	public void listChanged() {
		this.omen.permissions.accessChanged();
	}

	private boolean isOff(UUID player, CommandNode<CommandSourceStack> command) {
		List<String> off = this.omen.settings.get(RuleSettings.COMMANDS_OFF, player);

		if (off.isEmpty()) {
			return false;
		}

		CommandNode<CommandSourceStack> root = this.omen.server.getCommands().getDispatcher().getRoot();

		for (String name : off) {
			CommandNode<CommandSourceStack> other = root.getChild(name);

			if (name.equals(command.getName()) || other != null && meaning(other) == meaning(command)) {
				return true;
			}
		}

		return false;
	}

	/** Some commands are only another name for one. */
	private static CommandNode<CommandSourceStack> meaning(CommandNode<CommandSourceStack> command) {
		return command.getRedirect() == null ? command : command.getRedirect();
	}

	/** Leaves commands that are off out of what a player's game knows. */
	@SuppressWarnings("unchecked")
	public static boolean isHidden(CommandNode<?> parent, CommandNode<?> command, Object source) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen != null
			&& source instanceof CommandSourceStack stack
			&& stack.getEntity() instanceof ServerPlayer player
			&& parent == omen.server.getCommands().getDispatcher().getRoot()
			&& omen.commandRules.isOff(player.getUUID(), (CommandNode<CommandSourceStack>) command);
	}

	/**
	 * Why a command must not run, or null when it can. Looks at whoever really typed it, and also at commands after
	 * {@code /execute ... run}.
	 */
	public static @Nullable Component refusal(ParseResults<CommandSourceStack> command) {
		OmenServer omen = OmenServer.ifOnThread();
		Actor actor = omen == null ? null : Actor.of(command.getContext().getSource());

		// Command blocks, signs and functions are made by admins.
		if (actor == null || actor.isConsole()) {
			return null;
		}

		CommandNode<CommandSourceStack> root = omen.server.getCommands().getDispatcher().getRoot();

		for (CommandContextBuilder<CommandSourceStack> part = command.getContext(); part != null; part = part.getChild()) {
			if (part.getRootNode() == root && !part.getNodes().isEmpty()) {
				CommandNode<CommandSourceStack> node = part.getNodes().getFirst().getNode();

				if (omen.commandRules.isOff(actor.requireId(), node)) {
					return Text.bad(Text.tr("command.off", "The command /%s is switched off.", node.getName()));
				}
			}
		}

		return null;
	}
}
