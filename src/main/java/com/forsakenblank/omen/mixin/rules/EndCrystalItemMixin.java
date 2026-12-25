package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.context.UseOnContext;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCrystalItem.class)
abstract class EndCrystalItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffCrystals(UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
		if (Mechanics.isOff(RuleSettings.CRYSTALS)) {
			if (context.getPlayer() instanceof ServerPlayer player) {
				Mechanics.tell(player, RuleSettings.CRYSTALS.name());
				Mechanics.undo(player);
			}

			callback.setReturnValue(InteractionResult.FAIL);
		}
	}
}
