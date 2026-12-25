package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.core.OmenServer;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.commands.MsgCommand;
import net.minecraft.server.commands.TeamMsgCommand;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Private and team messages from players without lives can be kept from living ones too. */
@Mixin({MsgCommand.class, TeamMsgCommand.class})
abstract class MsgCommandMixin {
	@WrapWithCondition(method = "sendMessage", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;sendChatMessage(Lnet/minecraft/network/chat/OutgoingChatMessage;ZLnet/minecraft/network/chat/ChatType$Bound;)V"))
	private static boolean omen$mayWhisper(ServerPlayer reader, OutgoingChatMessage message, boolean filtered, ChatType.Bound names,
		@Local(argsOnly = true) CommandSourceStack source) {
		OmenServer omen = OmenServer.get();
		ServerPlayer writer = source.getPlayer();
		return omen == null || writer == null || omen.dead.mayWhisper(reader, writer);
	}
}
