package com.forsakenblank.omen.mixin.lucky;

import com.forsakenblank.omen.features.Features;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(LootTable.class)
abstract class LootTableMixin {
	/** Only chests and other containers are filled like this, the first time that someone looks inside. */
	@WrapMethod(method = "fill")
	private void omen$lucky(Container container, LootParams params, long seed, Operation<Void> original) {
		if (!(params.contextMap().getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) {
			original.call(container, params, seed);
			return;
		}

		Features.LUCKY.opening(player);

		try {
			original.call(container, params, seed);
		} finally {
			Features.LUCKY.opened();
		}
	}
}
