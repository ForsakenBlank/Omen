package com.forsakenblank.omen.mixin.hearts;

import com.forsakenblank.omen.features.hearts.MaxHearts;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Keeps golden hearts under the limit of {@link MaxHearts}. */
@Mixin(Player.class)
abstract class PlayerMixin {
	/** While a player is loaded, their health is not known yet. It is set after this, and that takes away what does not fit. */
	@ModifyVariable(method = "internalSetAbsorptionAmount", at = @At("HEAD"), argsOnly = true)
	private float omen$limitAbsorption(float absorption) {
		return (Object) this instanceof ServerPlayer player && player.tickCount > 0 ? MaxHearts.absorption(player, absorption) : absorption;
	}
}
