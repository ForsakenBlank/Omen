package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.bubble.BubbleRules;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import java.util.List;

import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.PotionContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AreaEffectCloud.class)
abstract class AreaEffectCloudMixin {
	@Shadow
	private PotionContents potionContents;

	/** Lingering potions and the breath of the dragon. */
	@ModifyExpressionValue(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<LivingEntity> omen$shelter(List<LivingEntity> victims) {
		return BubbleRules.shelter((Entity) (Object) this, this.potionContents, victims);
	}
}
