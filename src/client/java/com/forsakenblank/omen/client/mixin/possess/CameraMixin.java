package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Inside of a mob, the view turns with every move of the mouse and not only in every tick, and further than the head of the mob. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float omen$turn(Entity entity, float part, Operation<Float> original) {
		LocalPlayer player = MobSteering.drives(entity) ? Minecraft.getInstance().player : null;
		return player == null ? original.call(entity, part) : player.getYRot();
	}

	@WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float omen$tilt(Entity entity, float part, Operation<Float> original) {
		LocalPlayer player = MobSteering.drives(entity) ? Minecraft.getInstance().player : null;
		return player == null ? original.call(entity, part) : player.getXRot();
	}
}
