package com.forsakenblank.omen.mixin.ironstomach;

import com.forsakenblank.omen.features.Features;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(Consumable.class)
abstract class ConsumableMixin {
	/** Everything that is eaten goes through here. */
	@WrapMethod(method = "onConsume")
	private ItemStack omen$ironStomach(Level level, LivingEntity entity, ItemStack stack, Operation<ItemStack> original) {
		return entity instanceof ServerPlayer player
			? Features.IRON_STOMACH.eat(player, stack, (Consumable) (Object) this, () -> original.call(level, entity, stack))
			: original.call(level, entity, stack);
	}
}
