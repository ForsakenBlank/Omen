package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.EnchantmentCaps;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.enchantment.Enchantment;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.npc.villager.VillagerTrades$EnchantBookForEmeralds")
abstract class EnchantBookTradeMixin {
	@Unique
	private static final int OMEN$TRIES = 100;

	/** Librarians pick another book instead of a banned one. When there is none, Minecraft sells a normal book. */
	@WrapOperation(method = "getOffer", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;getRandomElementOf(Lnet/minecraft/tags/TagKey;Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
	private Optional<Holder<Enchantment>> omen$leaveOutBanned(Registry<Enchantment> registry, TagKey<Enchantment> tag, RandomSource random, Operation<Optional<Holder<Enchantment>>> original) {
		for (int i = 0; i < OMEN$TRIES; i++) {
			Optional<Holder<Enchantment>> picked = original.call(registry, tag, random);

			if (picked.isEmpty() || !EnchantmentCaps.isBanned(picked.get())) {
				return picked;
			}
		}

		return Optional.empty();
	}
}
