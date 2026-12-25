package com.forsakenblank.omen.mixin.messages;

import com.forsakenblank.omen.core.OmenServer;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@WrapOperation(method = "placeNewPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private void omen$joinMessage(PlayerList list, Component message, boolean overlay, Operation<Void> original, @Local(argsOnly = true) ServerPlayer player) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			original.call(list, message, overlay);
		} else {
			omen.messages.arrival(player, message, false);
		}
	}

	/**
	 * Chat and {@code /me} only reach as far as the message range. {@code /say} is for announcements. Nothing from players
	 * without lives reaches living ones when the server keeps them apart.
	 */
	@WrapWithCondition(
		method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Ljava/util/function/Predicate;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;sendChatMessage(Lnet/minecraft/network/chat/OutgoingChatMessage;ZLnet/minecraft/network/chat/ChatType$Bound;)V"))
	private boolean omen$inRange(ServerPlayer reader, OutgoingChatMessage message, boolean filtered, ChatType.Bound bound,
		@Local(argsOnly = true) @Nullable ServerPlayer writer) {
		OmenServer omen = OmenServer.get();
		return omen == null || writer == null
			|| omen.dead.mayRead(reader, writer) && (bound.chatType().is(ChatType.SAY_COMMAND) || omen.messages.chatReaches(reader, writer));
	}
}
