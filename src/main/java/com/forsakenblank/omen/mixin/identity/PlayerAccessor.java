package com.forsakenblank.omen.mixin.identity;

import java.util.OptionalInt;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Player.class)
public interface PlayerAccessor {
	@Accessor("DATA_SHOULDER_PARROT_LEFT")
	static EntityDataAccessor<OptionalInt> omen$leftParrot() {
		throw new AssertionError();
	}

	@Accessor("DATA_SHOULDER_PARROT_RIGHT")
	static EntityDataAccessor<OptionalInt> omen$rightParrot() {
		throw new AssertionError();
	}
}
