package com.forsakenblank.omen.mixin.moderation;

import com.forsakenblank.omen.moderation.blocks.BlockWatcher;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	/** Tells a second slab or candle, which is the same block, from everything else that changes a block a little. */
	@WrapMethod(method = "placeBlock")
	private boolean omen$rememberPlace(BlockPlaceContext context, BlockState state, Operation<Boolean> original) {
		if (context.getLevel().isClientSide()) {
			return original.call(context, state);
		}

		BlockPos before = BlockWatcher.place(context.getClickedPos().immutable());

		try {
			return original.call(context, state);
		} finally {
			BlockWatcher.place(before);
		}
	}
}
