package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hidden players do not count for sleeping. Otherwise the message about it tells how many players there really are. */
@Mixin(SleepStatus.class)
abstract class SleepStatusMixin {
	@ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
	private List<ServerPlayer> omen$countVisible(List<ServerPlayer> players) {
		return IdentityService.anyoneCloaked() ? players.stream().filter(player -> !IdentityService.isHidden(player)).toList() : players;
	}
}
