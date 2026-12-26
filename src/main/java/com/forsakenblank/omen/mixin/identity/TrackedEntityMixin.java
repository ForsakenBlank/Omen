package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.TrackedEntry;

import java.util.Set;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Decides in which games an entity exists. Someone who is hidden is not sent at all. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntityMixin implements TrackedEntry {
	@Shadow
	@Final
	Entity entity;

	@Shadow
	@Final
	Set<ServerPlayerConnection> seenBy;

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

	@Override
	public boolean omen$isShownTo(ServerPlayer viewer) {
		return this.seenBy.contains(viewer.connection);
	}

	/** Whoever looks through the eyes of this entity needs their camera set again. */
	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerEntity;addPairing(Lnet/minecraft/server/level/ServerPlayer;)V"))
	private void omen$appeared(ServerEntity shown, ServerPlayer viewer, Operation<Void> original) {
		original.call(shown, viewer);
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.spectate.appeared(viewer, this.entity);
			omen.possess.shown(viewer, this.entity);
		}
	}

	@WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;broadcastToPlayer(Lnet/minecraft/server/level/ServerPlayer;)Z"))
	private boolean omen$mayTrack(Entity entity, ServerPlayer viewer, Operation<Boolean> original) {
		IdentityService identity = IdentityService.get();
		return original.call(entity, viewer) && (identity == null || identity.mayTrack(viewer, entity));
	}
}
