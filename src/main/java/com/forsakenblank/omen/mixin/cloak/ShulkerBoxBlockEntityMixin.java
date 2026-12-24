package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shulker boxes count in their own way. */
@Mixin(ShulkerBoxBlockEntity.class)
abstract class ShulkerBoxBlockEntityMixin {
	@Inject(method = {"startOpen", "stopOpen"}, at = @At("HEAD"), cancellable = true)
	private void omen$useSilently(ContainerUser user, CallbackInfo callback) {
		if (IdentityService.isHidden(user.getLivingEntity())) {
			callback.cancel();
		}
	}
}
