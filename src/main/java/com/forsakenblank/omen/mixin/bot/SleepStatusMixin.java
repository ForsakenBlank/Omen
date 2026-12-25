package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Bots never sleep, so nobody waits for them. */
@Mixin(SleepStatus.class)
abstract class SleepStatusMixin {
	@ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
	private List<ServerPlayer> omen$countPlayers(List<ServerPlayer> players) {
		return players.stream().anyMatch(BotService::isBot) ? players.stream().filter(player -> !BotService.isBot(player)).toList() : players;
	}
}
