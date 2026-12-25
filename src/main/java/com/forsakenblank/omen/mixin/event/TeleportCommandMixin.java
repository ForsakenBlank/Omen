package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.Arenas;

import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TeleportCommand.class)
abstract class TeleportCommandMixin {
	/** Someone who is moved by an admin may go into and out of every arena. */
	@Inject(method = "performTeleport", at = @At("HEAD"))
	private static void omen$letPass(CallbackInfo callback, @Local(argsOnly = true) Entity entity) {
		Arenas.letPass(entity);
	}
}
