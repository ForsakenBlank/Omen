package com.forsakenblank.omen.mixin.weapon;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The single steps of an explosion. */
@Mixin(ServerExplosion.class)
public interface ServerExplosionInvoker {
	/** Already without the blocks that an arena protects. */
	@Invoker("calculateExplodedPositions")
	List<BlockPos> omen$calculateExplodedPositions();

	@Invoker("hurtEntities")
	void omen$hurtEntities();

	@Invoker("createFire")
	void omen$createFire(List<BlockPos> blocks);
}
