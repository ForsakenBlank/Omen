package com.forsakenblank.omen.mixin.movement;

import com.forsakenblank.omen.features.waterwalker.WaterWalker;
import com.forsakenblank.omen.movement.FluidSurface;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets players stand on fluids. Runs on their own game, and on the server so that it does not think they fall in. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "collide", at = @At("RETURN"))
	private Vec3 omen$standOnFluid(Vec3 movement, Vec3 wanted) {
		if (!((Object) this instanceof Player player)) {
			return movement;
		}

		int level = WaterWalker.level(player);
		return level == 0 ? movement : FluidSurface.stop(player, movement, wanted, fluid -> WaterWalker.holds(player, level, fluid));
	}
}
