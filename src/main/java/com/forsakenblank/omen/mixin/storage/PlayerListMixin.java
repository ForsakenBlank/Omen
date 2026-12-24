package com.forsakenblank.omen.mixin.storage;

import com.forsakenblank.omen.core.OmenServer;

import java.util.Optional;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Saving and loading players, which has to stay in step with the storage of Omen. */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@Inject(method = "save", at = @At("TAIL"))
	private void omen$saveTogether(ServerPlayer player, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.storage.saving(player);
		}
	}

	/**
	 * Everything that an admin changed while the player was offline has to be in the file before it is read. While joining, it
	 * is also read earlier and on another thread, but then only for the place where the player appears.
	 */
	@Inject(method = "loadPlayerData", at = @At("HEAD"))
	private void omen$finishOfflineChanges(NameAndId player, CallbackInfoReturnable<Optional<CompoundTag>> callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null && omen.server.isSameThread()) {
			omen.offlineItems.joining(player.id());
		}
	}
}
