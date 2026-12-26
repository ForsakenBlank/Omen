package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player's own game moves the mob that they are inside of. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "isLocalClientAuthoritative", at = @At("RETURN"))
	private boolean omen$isDriven(boolean here) {
		return here || MobSteering.drives((Entity) (Object) this);
	}

	/** Spectators see everything that is invisible. Whoever is inside of a mob must not, although their game says that they are one. */
	@ModifyReturnValue(method = "isInvisibleTo", at = @At("RETURN"))
	private boolean omen$stayInvisible(boolean invisible, Player player) {
		if (invisible || !MobSteering.isInside() || !player.isLocalPlayer()) {
			return invisible;
		}

		Entity entity = (Entity) (Object) this;
		Team team = entity.getTeam();
		return entity.isInvisible() && (team == null || player.getTeam() != team || !team.canSeeFriendlyInvisibles());
	}

	/** What pushes it comes in its own message, because this one would take away the speed that it has here. */
	@Inject(method = "lerpMotion", at = @At("HEAD"), cancellable = true)
	private void omen$keepSpeed(Vec3 speed, CallbackInfo callback) {
		if (MobSteering.drives((Entity) (Object) this)) {
			callback.cancel();
		}
	}
}
