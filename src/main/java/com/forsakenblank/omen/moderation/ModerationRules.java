package com.forsakenblank.omen.moderation;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;

import java.util.Set;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Which commands players cannot run while they are frozen or muted. */
public final class ModerationRules {
	/** Every command of Minecraft that says something to others. Other names for them lead to these. */
	private static final Set<String> TALKING = Set.of("msg", "teammsg", "me", "say");

	private ModerationRules() {
	}

	/** Why a command must not run, or null when it can. Looks at whoever really typed it. */
	public static @Nullable Component refusal(ParseResults<CommandSourceStack> command) {
		OmenServer omen = OmenServer.ifOnThread();
		Actor actor = omen == null ? null : Actor.of(command.getContext().getSource());

		if (actor == null || actor.isConsole()) {
			return null;
		}

		if (omen.freeze.isFrozen(actor.requireId())) {
			return Text.bad(FreezeService.message());
		}

		return omen.punishments.isMuted(actor.requireId()) && isTalking(omen, command) ? Text.bad(omen.punishments.muteMessage(actor.requireId())) : null;
	}

	/** Also finds them after {@code /execute ... run}. */
	private static boolean isTalking(OmenServer omen, ParseResults<CommandSourceStack> command) {
		CommandNode<CommandSourceStack> root = omen.server.getCommands().getDispatcher().getRoot();

		for (CommandContextBuilder<CommandSourceStack> part = command.getContext(); part != null; part = part.getChild()) {
			if (part.getRootNode() == root && !part.getNodes().isEmpty()) {
				CommandNode<CommandSourceStack> node = part.getNodes().getFirst().getNode();

				if (TALKING.contains((node.getRedirect() == null ? node : node.getRedirect()).getName())) {
					return true;
				}
			}
		}

		return false;
	}
}
