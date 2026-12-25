package com.forsakenblank.omen.mixin.messages;

import com.forsakenblank.omen.core.OmenServer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The three ways a death message is sent, depending on the team. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private void omen$deathForAll(PlayerList list, Component message, boolean overlay, Operation<Void> original) {
		ServerPlayer victim = (ServerPlayer) (Object) this;
		OmenServer omen = OmenServer.get();

		if (omen == null || !omen.messages.changesDeath(victim)) {
			original.call(list, message, overlay);
		} else {
			omen.messages.death(victim, message, reader -> true);
		}
	}

	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemToTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V"))
	private void omen$deathForTeam(PlayerList list, Player player, Component message, Operation<Void> original) {
		ServerPlayer victim = (ServerPlayer) (Object) this;
		OmenServer omen = OmenServer.get();

		if (omen == null || !omen.messages.changesDeath(victim)) {
			original.call(list, player, message);
		} else {
			PlayerTeam team = victim.getTeam();
			omen.messages.death(victim, message, reader -> reader != victim && reader.getTeam() == team);
		}
	}

	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemToAllExceptTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V"))
	private void omen$deathForOthers(PlayerList list, Player player, Component message, Operation<Void> original) {
		ServerPlayer victim = (ServerPlayer) (Object) this;
		OmenServer omen = OmenServer.get();

		if (omen == null || !omen.messages.changesDeath(victim)) {
			original.call(list, player, message);
		} else {
			PlayerTeam team = victim.getTeam();
			omen.messages.death(victim, message, reader -> team == null || reader.getTeam() != team);
		}
	}
}
