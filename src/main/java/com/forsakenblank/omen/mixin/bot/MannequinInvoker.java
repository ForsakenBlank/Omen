package com.forsakenblank.omen.mixin.bot;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mannequin.class)
public interface MannequinInvoker {
	@Invoker("setProfile")
	void omen$setProfile(ResolvableProfile profile);

	@Invoker("setHideDescription")
	void omen$setHideDescription(boolean hide);
}
