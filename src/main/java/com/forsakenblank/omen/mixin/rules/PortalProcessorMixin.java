package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.DimensionLocks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PortalProcessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.portal.TeleportTransition;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PortalProcessor.class)
abstract class PortalProcessorMixin {
	@Shadow
	@Final
	private Portal portal;

	/** Before Minecraft looks for the other side, because that would already make a portal there. */
	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void omen$lockDimensions(ServerLevel level, Entity entity, CallbackInfoReturnable<@Nullable TeleportTransition> callback) {
		// Both kinds lead out again from the other side, which always works.
		if (this.portal instanceof NetherPortalBlock && level.dimension() != Level.NETHER && DimensionLocks.keepsOut(entity, Level.NETHER)
			|| this.portal instanceof EndPortalBlock && level.dimension() != Level.END && DimensionLocks.keepsOut(entity, Level.END)) {
			callback.setReturnValue(null);
		}
	}
}
