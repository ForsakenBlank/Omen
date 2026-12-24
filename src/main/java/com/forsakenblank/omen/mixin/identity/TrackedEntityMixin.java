package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.TrackedEntry;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Decides in which games an entity exists. Someone who is hidden is not sent at all. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntityMixin implements TrackedEntry {
	@Shadow
	public abstract void removePlayer(ServerPlayer player);

	@Shadow
	public abstract void updatePlayer(ServerPlayer player);

	@Override
	public void omen$remove(ServerPlayer viewer) {
		this.removePlayer(viewer);
	}

	@Override
	public void omen$update(ServerPlayer viewer) {
		this.updatePlayer(viewer);
	}

	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;broadcastToPlayer(Lnet/minecraft/server/level/ServerPlayer;)Z"))
	private boolean omen$mayTrack(Entity entity, ServerPlayer viewer, Operation<Boolean> original) {
		IdentityService identity = IdentityService.get();
		return original.call(entity, viewer) && (identity == null || identity.mayTrack(viewer, entity));
	}
}
