package com.forsakenblank.omen.mixin.messages;

import com.forsakenblank.omen.core.OmenServer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.network.chat.Component;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerAdvancements.class)
abstract class PlayerAdvancementsMixin {
	@Shadow
	private ServerPlayer player;

	/** The lambda in {@code award} that announces an advancement. */
	@WrapOperation(method = "method_53637", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private void omen$advancementMessage(PlayerList list, Component message, boolean overlay, Operation<Void> original) {
		OmenServer omen = OmenServer.get();

		if (omen == null) {
			original.call(list, message, overlay);
		} else {
			omen.messages.advancement(this.player, message);
		}
	}
}
