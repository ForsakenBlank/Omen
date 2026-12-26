package com.forsakenblank.omen.mixin.lucky;

import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.lucky.LuckyTable;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantmentMenu.class)
abstract class EnchantmentMenuMixin implements LuckyTable {
	@Shadow
	@Final
	public int[] costs;

	@Shadow
	public abstract int getEnchantmentSeed();

	@Unique
	private @Nullable ServerPlayer omen$player;
	@Unique
	private boolean omen$improved;

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
	private void omen$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo callback) {
		this.omen$player = inventory.player instanceof ServerPlayer player ? player : null;
	}

	/** Lucky only makes the most expensive offer better. */
	@ModifyReturnValue(method = "getEnchantmentList", at = @At("RETURN"))
	private List<EnchantmentInstance> omen$lucky(List<EnchantmentInstance> offer, @Local(argsOnly = true) RegistryAccess registries,
		@Local(argsOnly = true) ItemStack item, @Local(argsOnly = true, ordinal = 0) int slot, @Local(argsOnly = true, ordinal = 1) int cost) {
		this.omen$improved = false;

		if (this.omen$player == null || slot != this.omen$best()) {
			return offer;
		}

		List<EnchantmentInstance> better = Features.LUCKY.improve(this.omen$player, registries, item, ((long) this.getEnchantmentSeed() << 2) | slot, cost, offer);
		this.omen$improved = better != offer;
		return better;
	}

	@Unique
	private int omen$best() {
		int best = 0;

		for (int slot = 1; slot < this.costs.length; slot++) {
			if (this.costs[slot] >= this.costs[best]) {
				best = slot;
			}
		}

		return best;
	}

	@Override
	public boolean omen$isImproved() {
		return this.omen$improved;
	}
}
