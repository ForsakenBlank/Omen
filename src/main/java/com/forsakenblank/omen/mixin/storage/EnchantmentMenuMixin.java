package com.forsakenblank.omen.mixin.storage;

import com.forsakenblank.omen.features.stations.PortableEnchanting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentMenu.class)
abstract class EnchantmentMenuMixin {
	/** A portable table counts the bookshelves of its setting, and not those around the player. This is the part of slotsChanged that looks for them. */
	@WrapOperation(method = "method_17411", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/EnchantingTableBlock;isValidBookShelf(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean omen$countOwnShelves(Level level, BlockPos table, BlockPos shelf, Operation<Boolean> original) {
		return (Object) this instanceof PortableEnchanting portable
			? EnchantingTableBlock.BOOKSHELF_OFFSETS.indexOf(shelf) < portable.shelves()
			: original.call(level, table, shelf);
	}
}
