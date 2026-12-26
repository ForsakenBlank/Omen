package com.forsakenblank.omen.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /omen recall accept}, for a teammate who was asked to come along. */
final class RecallCommands {
	private RecallCommands() {
	}

	/** Has no requirement, because whoever is asked does not need the ability, and Minecraft would ask before every click. */
	static LiteralArgumentBuilder<CommandSourceStack> recall() {
		return Commands.literal("recall").then(Commands.literal("accept")
			.executes(CommandTools.run(call -> call.omen().recall.accept(call.actor().requirePlayer()))));
	}
}
