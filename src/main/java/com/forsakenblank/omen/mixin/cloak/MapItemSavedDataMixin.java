package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.features.possess.PossessService;
import com.forsakenblank.omen.features.smokebomb.SmokeService;
import com.forsakenblank.omen.identity.Disguise;
import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Everyone with a copy of the same map sees where the others are, unless they wear a carved pumpkin. This works like one. */
@Mixin(MapItemSavedData.class)
abstract class MapItemSavedDataMixin {
	@ModifyReturnValue(method = "hasMapInvisibilityItemEquipped", at = @At("RETURN"))
	private static boolean omen$hideMarker(boolean hidden, Player player) {
		return hidden || IdentityService.isHidden(player) || IdentityService.disguise(player) instanceof Disguise.AsMob || SmokeService.isInside(player) || PossessService.isInside(player);
	}
}
