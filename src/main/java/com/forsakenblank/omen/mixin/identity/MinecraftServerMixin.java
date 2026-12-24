package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.IdentityService;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The number and names of players that are shown in the server list, before joining. */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
	@ModifyExpressionValue(method = "buildPlayerStatus", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"))
	private List<ServerPlayer> omen$publicPlayers(List<ServerPlayer> players) {
		IdentityService identity = IdentityService.get();
		return identity == null ? players : identity.publicPlayers();
	}

	@ModifyExpressionValue(method = "buildPlayerStatus", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;allowsListing()Z"))
	private boolean omen$mayBeListed(boolean allowed, @Local ServerPlayer player) {
		IdentityService identity = IdentityService.get();
		return allowed && (identity == null || identity.publicName(player) != null);
	}

	@WrapOperation(method = "buildPlayerStatus", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;nameAndId()Lnet/minecraft/server/players/NameAndId;"))
	private NameAndId omen$publicName(ServerPlayer player, Operation<NameAndId> original) {
		IdentityService identity = IdentityService.get();
		NameAndId name = identity == null ? null : identity.publicName(player);
		return name == null ? original.call(player) : name;
	}
}
