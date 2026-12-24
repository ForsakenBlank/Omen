package com.forsakenblank.omen.mixin;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Shows who really typed a command, which {@code /execute as} does not change. */
@Mixin(CommandSourceStack.class)
public interface CommandSourceStackAccessor {
	@Accessor("source")
	CommandSource omen$getSource();
}
