package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.Quiet;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the particles and vibrations of hidden players from everyone else. Sounds are in {@link PlayerListMixin}. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
	private void omen$tickQuietly(Entity entity, Operation<Void> original) {
		omen$quietly(entity, original);
	}

	@WrapOperation(method = "tickPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;rideTick()V"))
	private void omen$rideQuietly(Entity entity, Operation<Void> original) {
		omen$quietly(entity, original);
	}

	@Unique
	private static void omen$quietly(Entity entity, Operation<Void> original) {
		ServerPlayer actor = Quiet.actorOf(entity);

		if (actor == null) {
			if (!(entity instanceof Projectile projectile)) {
				original.call(entity);
				return;
			}

			Projectile flying = Quiet.fly(projectile);

			try {
				original.call(entity);
			} finally {
				Quiet.fly(flying);
			}

			return;
		}

		ServerPlayer before = Quiet.enter(actor);

		try {
			original.call(entity);
		} finally {
			Quiet.leave(before);
		}
	}

	@Inject(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z", at = @At("HEAD"), cancellable = true)
	private void omen$hideParticles(ServerPlayer viewer, boolean far, double x, double y, double z, Packet<?> packet, CallbackInfoReturnable<Boolean> callback) {
		if (Quiet.hidesParticles(viewer)) {
			callback.setReturnValue(false);
		}
	}

	@Inject(method = "gameEvent", at = @At("HEAD"), cancellable = true)
	private void omen$hideVibration(Holder<GameEvent> event, Vec3 position, GameEvent.Context context, CallbackInfo callback) {
		if (Quiet.hidesVibration(context.sourceEntity())) {
			callback.cancel();
		}
	}
}
