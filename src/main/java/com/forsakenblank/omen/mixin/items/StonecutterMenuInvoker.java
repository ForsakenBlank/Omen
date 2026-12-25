package com.forsakenblank.omen.mixin.items;

import net.minecraft.world.inventory.StonecutterMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(StonecutterMenu.class)
public interface StonecutterMenuInvoker {
	/** Works out the result again. */
	@Invoker("setupResultSlot")
	void omen$setupResultSlot(int recipe);
}
