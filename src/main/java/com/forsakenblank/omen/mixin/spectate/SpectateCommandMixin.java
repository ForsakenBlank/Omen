package com.forsakenblank.omen.mixin.spectate;

import net.minecraft.server.commands.SpectateCommand;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SpectateCommand.class)
abstract class SpectateCommandMixin {
	/** Minecraft has a command for operators with the same name. It makes room, and still works under this one. */
	@ModifyArg(method = "register", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/Commands;literal(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"))
	private static String omen$makeRoom(String name) {
		return "minecraft:" + name;
	}
}
