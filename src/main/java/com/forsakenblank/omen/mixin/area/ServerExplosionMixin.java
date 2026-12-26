package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.features.bubble.BubbleRules;
import com.forsakenblank.omen.features.bubble.ShieldedExplosion;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps explosions out of bubbles, for bodies, things and blocks. The ones of super weapons go through the same methods. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin implements ShieldedExplosion {
	@Unique
	private BubbleRules.@Nullable Shields omen$shields;

	@Unique
	private BubbleRules.Shields omen$shields() {
		if (this.omen$shields == null) {
			this.omen$shields = BubbleRules.shields((ServerExplosion) (Object) this);
		}

		return this.omen$shields;
	}

	@Override
	public boolean omen$isShielded(BlockPos pos) {
		BubbleRules.Shields shields = this.omen$shields();
		return !shields.isEmpty() && shields.covers(Vec3.atCenterOf(pos));
	}

	@Override
	public void omen$payShields() {
		this.omen$shields().pay((ServerExplosion) (Object) this);
	}

	@ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
	private List<BlockPos> omen$spareBlocks(List<BlockPos> blocks) {
		if (this.omen$shields().isEmpty()) {
			return blocks;
		}

		List<BlockPos> kept = new ArrayList<>(blocks);
		kept.removeIf(this::omen$isShielded);
		return kept;
	}

	@WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;ignoreExplosion(Lnet/minecraft/world/level/Explosion;)Z"))
	private boolean omen$spareBodies(Entity entity, Explosion explosion, Operation<Boolean> original) {
		BubbleRules.Shields shields = this.omen$shields();
		return original.call(entity, explosion) || !shields.isEmpty() && shields.covers(Area.middle(entity));
	}

	@Inject(method = "explode", at = @At("RETURN"))
	private void omen$pay(CallbackInfoReturnable<Integer> callback) {
		this.omen$payShields();
	}
}
