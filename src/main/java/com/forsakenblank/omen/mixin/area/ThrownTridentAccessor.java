package com.forsakenblank.omen.mixin.area;

import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ThrownTrident.class)
public interface ThrownTridentAccessor {
	/** After this it hurts nobody, and comes back when it has Loyalty. */
	@Accessor("dealtDamage")
	void omen$setDealtDamage(boolean dealtDamage);
}
