package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.moderation.FreezeService;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	/** Closer than this is only rounding. */
	private static final double OMEN$TOLERANCE = 0.05;

	@Shadow
	public ServerPlayer player;

	/** The game of someone who watches another player, is frozen, or has to stay in place, does not decide where they are. */
	@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;updateAwaitingTeleport()Z"))
	private boolean omen$stayInPlace(ServerGamePacketListenerImpl listener, Operation<Boolean> original, @Local(argsOnly = true) ServerboundMovePlayerPacket packet) {
		if (original.call(listener)) {
			return true;
		}

		if (!SpectateService.isHeld(this.player) && !FreezeService.isFrozen(this.player)) {
			return false;
		}

		Vec3 place = this.player.position();

		if (packet.hasPosition() && !place.closerThan(new Vec3(packet.getX(0), packet.getY(0), packet.getZ(0)), OMEN$TOLERANCE)) {
			this.player.connection.teleport(new PositionMoveRotation(place, Vec3.ZERO, 0, 0), Relative.ROTATION);
		}

		return true;
	}

	/** Minecraft's own menu for spectators finds everyone, also who must not be watched. */
	@Inject(method = "handleTeleportToEntityPacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isSpectator()Z"), cancellable = true)
	private void omen$pickToWatch(ServerboundTeleportToEntityPacket packet, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen == null || !this.player.isSpectator()) {
			return;
		}

		for (ServerLevel level : omen.server.getAllLevels()) {
			Entity entity = packet.getEntity(level);

			if (entity != null) {
				if (omen.spectate.picked(this.player, entity)) {
					callback.cancel();
				}

				return;
			}
		}
	}
}
