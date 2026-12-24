package com.forsakenblank.omen.mixin.movement;

import com.forsakenblank.omen.core.OmenServer;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft's own checks for speed and flying leave room for what Omen allowed, and only for that. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Shadow
	private @Nullable Vec3 awaitingPositionFromClient;

	@ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;shouldCheckPlayerMovement(Z)Z"))
	private boolean omen$allowSpeed(boolean checks, @Local(argsOnly = true) ServerboundMovePlayerPacket packet) {
		OmenServer omen = checks ? OmenServer.get() : null;

		if (omen == null) {
			return checks;
		}

		Vec3 place = new Vec3(packet.getX(this.player.getX()), packet.getY(this.player.getY()), packet.getZ(this.player.getZ()));
		return !omen.movement.canHaveReached(this.player, place);
	}

	@ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;allowFlight()Z"))
	private boolean omen$allowFloating(boolean allowed) {
		OmenServer omen = allowed ? null : OmenServer.get();
		return allowed || omen != null && omen.movement.canFloat(this.player);
	}

	/** Only gets here on the server thread, because Minecraft leaves with an exception on the other one. */
	@Inject(method = "handleMovePlayer", at = @At("RETURN"))
	private void omen$moved(ServerboundMovePlayerPacket packet, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.movement.moved(this.player, packet.isOnGround(), this.awaitingPositionFromClient != null);
		}
	}
}
