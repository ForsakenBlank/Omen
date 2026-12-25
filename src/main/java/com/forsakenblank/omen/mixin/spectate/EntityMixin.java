package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.features.spectate.SpectateService;
import com.forsakenblank.omen.moderation.FreezeService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityMixin {
	/** Whoever watches someone in a portal is taken along with them, and does not go through it as well. Whoever is frozen stays. */
	@ModifyReturnValue(method = "canUsePortal", at = @At("RETURN"))
	private boolean omen$noPortals(boolean allowed) {
		return allowed && !SpectateService.isWatching((Entity) (Object) this) && !FreezeService.isFrozen((Entity) (Object) this);
	}
}
