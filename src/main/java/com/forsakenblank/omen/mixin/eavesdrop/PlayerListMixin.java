package com.forsakenblank.omen.mixin.eavesdrop;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every sound in the world goes through here. */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@Inject(method = "broadcast", at = @At("HEAD"))
	private void omen$listen(@Nullable Player cause, double x, double y, double z, double reach, ResourceKey<Level> world, Packet<?> packet, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.listeners.sent(cause, new Vec3(x, y, z), reach, world, packet);
		}
	}
}
