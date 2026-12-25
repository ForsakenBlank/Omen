package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Orbs do not fly to hidden players, because everyone would see where they go. They can still walk into them. */
@Mixin(ExperienceOrb.class)
abstract class ExperienceOrbMixin {
	@Shadow
	private @Nullable Player followingPlayer;

	@Inject(method = "followNearbyPlayer", at = @At("HEAD"))
	private void omen$stopFollowing(CallbackInfo callback) {
		if (IdentityService.isHidden(this.followingPlayer)) {
			this.followingPlayer = null;
		}
	}

	@WrapOperation(method = "followNearbyPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getNearestPlayer(Lnet/minecraft/world/entity/Entity;D)Lnet/minecraft/world/entity/player/Player;"))
	private @Nullable Player omen$followVisible(Level level, Entity orb, double range, Operation<@Nullable Player> original) {
		Player nearest = original.call(level, orb, range);
		return omen$isLeftAlone(nearest)
			? level.getNearestPlayer(orb.getX(), orb.getY(), orb.getZ(), range, EntitySelector.NO_SPECTATORS.and(player -> !omen$isLeftAlone(player)))
			: nearest;
	}

	/** Bots pick nothing up, so orbs that fly to them would never get to anyone. */
	@Unique
	private static boolean omen$isLeftAlone(@Nullable Entity player) {
		return IdentityService.isHidden(player) || BotService.isBot(player);
	}
}
