package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.CommandRules;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
	@ModifyReturnValue(method = "getProfilePermissions", at = @At("RETURN"))
	private LevelBasedPermissionSet omen$switchCheats(LevelBasedPermissionSet permissions, @Local(argsOnly = true) NameAndId player) {
		return CommandRules.permissions(player, permissions);
	}
}
