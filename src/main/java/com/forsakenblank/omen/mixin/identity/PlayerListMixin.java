package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.Quiet;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	/** Before the join message, so that nobody hears of someone who is cloaked again right away. */
	@Inject(method = "placeNewPlayer", at = @At("HEAD"))
	private void omen$joining(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.joining(player);
		}
	}

	/** Every sound and effect in the world goes through this. */
	@WrapWithCondition(method = "broadcast", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private boolean omen$mayHear(ServerGamePacketListenerImpl connection, Packet<?> packet, @Local(argsOnly = true) @Nullable Player cause) {
		return !Quiet.hidesFrom(connection.player, cause);
	}

	/** Used for suggestions, and for programs that ask who is online. */
	@Inject(method = "getPlayerNamesArray", at = @At("HEAD"), cancellable = true)
	private void omen$publicNames(CallbackInfoReturnable<String[]> callback) {
		IdentityService identity = IdentityService.get();

		// Programs ask from another thread.
		if (identity != null) {
			callback.setReturnValue(identity.publicNames());
		}
	}
}
