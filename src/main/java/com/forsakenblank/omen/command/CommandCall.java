package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.mixin.CommandSourceStackAccessor;
import com.forsakenblank.omen.permission.Role;

import java.util.Locale;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** One command that is being run, with who runs it and what they typed. */
record CommandCall(OmenServer omen, Actor actor, CommandContext<CommandSourceStack> context) {
	String text(String argument) {
		return StringArgumentType.getString(this.context, argument);
	}

	/** An ID, which is always lower case. */
	String id(String argument) {
		return this.text(argument).toLowerCase(Locale.ROOT);
	}

	int number(String argument) {
		return IntegerArgumentType.getInteger(this.context, argument);
	}

	NameAndId player(String argument) throws RefusedException {
		String typed = this.text(argument);

		if (this.omen.server.getPlayerList().getPlayerByName(typed) == null) {
			ServerPlayer viewer = this.actor.player();

			if (this.omen.identity.seesThrough(this.actor)) {
				ServerPlayer shown = this.omen.identity.byOwnShownName(typed);

				if (shown != null) {
					return shown.nameAndId();
				}
			} else if (viewer != null && this.omen.identity.isMadeUp(viewer, typed)) {
				// Otherwise it would be about whoever really has this name, who may never have been here.
				throw new RefusedException(Text.tr("player.unknown", "There is no player called %s.", typed));
			}
		}

		return this.omen.players.find(typed);
	}

	Role role(String argument) throws RefusedException {
		return this.omen.roles.require(this.id(argument));
	}

	/** Answers whoever typed the command, also when {@code /execute as} was used. */
	void reply(Component message) {
		reply(this.context.getSource(), message);
	}

	static void reply(CommandSourceStack stack, Component message) {
		CommandSource source = ((CommandSourceStackAccessor) stack).omen$getSource();
		source.sendSystemMessage(message);
	}

	static void fail(CommandSourceStack stack, Component reason) {
		reply(stack, Text.bad(reason));
	}
}
