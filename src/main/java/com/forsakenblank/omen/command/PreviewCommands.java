package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.Preview;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** {@code /omen preview} */
final class PreviewCommands {
	private static final String PLAYER = "player";
	private static final String ROLE = "role";

	private PreviewCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("preview").requires(CommandTools.has(AdminTool.PREVIEW))
			.then(Commands.literal(PLAYER).then(CommandTools.player(PLAYER).executes(CommandTools.admin(call -> {
				ServerPlayer viewer = viewer(call);
				NameAndId target = call.player(PLAYER);
				Preview.showPlayer(call.omen(), viewer, target);
			}))))
			.then(Commands.literal(ROLE).then(CommandTools.role(ROLE).executes(CommandTools.admin(call -> {
				ServerPlayer viewer = viewer(call);
				Role role = call.role(ROLE);
				Preview.showRole(call.omen(), viewer, role);
			}))));
	}

	private static ServerPlayer viewer(CommandCall call) throws RefusedException {
		call.omen().permissions.require(call.actor(), AdminTool.PREVIEW);
		ServerPlayer player = call.actor().requirePlayer();

		if (!call.omen().handshake.hasOmen(player.getUUID())) {
			throw new RefusedException(Text.tr("preview.needs_client", "The preview is a screen, so you need Omen on your own game."));
		}

		return player;
	}
}
