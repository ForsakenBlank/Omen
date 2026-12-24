package com.forsakenblank.omen.client.mixin.movement;

import com.forsakenblank.omen.client.movement.ClientMovement;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Someone who hangs still on a wall does not slide along it. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
	private Vec3 omen$hangStill(Vec3 input) {
		return ((Player) (Object) this).isLocalPlayer() && ClientMovement.isHanging() ? Vec3.ZERO : input;
	}
}
