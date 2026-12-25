package com.forsakenblank.omen.mixin.identity;

import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	/** If something in the hand is being used. */
	@Accessor("DATA_LIVING_ENTITY_FLAGS")
	static EntityDataAccessor<Byte> omen$flags() {
		throw new AssertionError();
	}

	@Accessor("DATA_EFFECT_PARTICLES")
	static EntityDataAccessor<List<ParticleOptions>> omen$effectParticles() {
		throw new AssertionError();
	}

	@Accessor("DATA_ARROW_COUNT_ID")
	static EntityDataAccessor<Integer> omen$arrowCount() {
		throw new AssertionError();
	}

	@Accessor("DATA_STINGER_COUNT_ID")
	static EntityDataAccessor<Integer> omen$stingerCount() {
		throw new AssertionError();
	}

	@Accessor("SLEEPING_POS_ID")
	static EntityDataAccessor<Optional<BlockPos>> omen$sleepingPos() {
		throw new AssertionError();
	}

	@Invoker("getHurtSound")
	@Nullable SoundEvent omen$getHurtSound(DamageSource source);

	@Invoker("getDeathSound")
	@Nullable SoundEvent omen$getDeathSound();

	/** Works out again if effects make this entity invisible. */
	@Invoker("updateInvisibilityStatus")
	void omen$updateInvisibilityStatus();
}
