package com.forsakenblank.omen.mixin.lives;

import com.forsakenblank.omen.lives.LivesService;
import com.forsakenblank.omen.moderation.FreezeService;

import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ghosts and frozen players cannot drop, stab or move items. The inject comes after the packet was moved to the server thread. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket;getAction()Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;"), cancellable = true)
	private void omen$ghostActions(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
		if (!LivesService.isGhost(this.player) && !FreezeService.isFrozen(this.player)) {
			return;
		}

		switch (packet.getAction()) {
			case DROP_ITEM, DROP_ALL_ITEMS, STAB, SWAP_ITEM_WITH_OFFHAND -> {
				this.player.inventoryMenu.sendAllDataToRemote();
				callback.cancel();
			}
			default -> {
			}
		}
	}

	@Inject(method = "handleContainerClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"), cancellable = true)
	private void omen$ghostClicks(ServerboundContainerClickPacket packet, CallbackInfo callback) {
		if (LivesService.isGhost(this.player) || FreezeService.isFrozen(this.player)) {
			this.player.containerMenu.sendAllDataToRemote();
			callback.cancel();
		}
	}
}
