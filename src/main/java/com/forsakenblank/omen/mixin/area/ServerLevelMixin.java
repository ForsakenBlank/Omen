package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.bubble.BubbleRules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	/** Looks if something flew or fell into a bubble without hitting anything. */
	@WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
	private void omen$keepOut(Entity entity, Operation<Void> original) {
		if (!BubbleRules.isWatched(entity)) {
			original.call(entity);
			return;
		}

		Vec3 before = entity.position();
		original.call(entity);
		BubbleRules.moved(entity, before);
	}
}
