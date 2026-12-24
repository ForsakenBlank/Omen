package com.forsakenblank.omen.mixin.storage;

import com.forsakenblank.omen.features.enderchest.EnderChestSize;

import net.minecraft.world.inventory.PlayerEnderChestContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Always has room for the most rows there can be, also when fewer are shown. So making it smaller never loses anything. */
@Mixin(PlayerEnderChestContainer.class)
abstract class PlayerEnderChestContainerMixin {
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SimpleContainer;<init>(I)V"))
	private static int omen$makeRoom(int size) {
		return Math.max(size, EnderChestSize.MOST_SLOTS);
	}
}
