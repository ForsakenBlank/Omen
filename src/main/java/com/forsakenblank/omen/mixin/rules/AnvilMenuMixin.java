package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.AnvilDupe;
import com.forsakenblank.omen.rules.EnchantmentCaps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
	/** If there is an anvil right before something is taken out of it. */
	@Unique
	private boolean omen$isThere;

	private AnvilMenuMixin(@Nullable MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	/** Lets two of the same level go above the normal highest one. */
	@WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
	private int omen$useCap(Enchantment enchantment, Operation<Integer> original) {
		return EnchantmentCaps.mostInAnvil(enchantment, original.call(enchantment));
	}

	@Inject(method = "onTake", at = @At("HEAD"))
	private void omen$look(Player user, ItemStack taken, CallbackInfo callback) {
		this.omen$isThere = this.access.evaluate((level, pos) -> level.getBlockState(pos).is(BlockTags.ANVIL), false);
	}

	/** Everything about the use is done, and the block is only gone when that broke it. */
	@Inject(method = "onTake", at = @At("TAIL"))
	private void omen$dupe(Player user, ItemStack taken, CallbackInfo callback) {
		if (this.omen$isThere && user instanceof ServerPlayer player) {
			this.access.execute((level, pos) -> {
				if (level instanceof ServerLevel world && !level.getBlockState(pos).is(BlockTags.ANVIL)) {
					AnvilDupe.broke(player, world, pos, taken);
				}
			});
		}
	}
}
