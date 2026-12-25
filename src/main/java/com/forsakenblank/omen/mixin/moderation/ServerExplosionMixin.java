package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.log.LifeEntry;
import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.world.level.ServerExplosion;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
	/** What an explosion breaks was done by whoever caused it. */
	@WrapMethod(method = "explode")
	private int omen$rememberCause(Operation<Integer> original) {
		LifeEntry.Person before = BlockWatcher.explode((ServerExplosion) (Object) this);

		try {
			return original.call();
		} finally {
			BlockWatcher.exploded(before);
		}
	}
}
