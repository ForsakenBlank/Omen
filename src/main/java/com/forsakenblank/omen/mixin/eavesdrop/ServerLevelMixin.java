package com.forsakenblank.omen.mixin.eavesdrop;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Except for explosions, which are sent to every player on their own. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@Inject(method = "explode", at = @At("TAIL"))
	private void omen$listen(@Nullable Entity source, @Nullable DamageSource damage, @Nullable ExplosionDamageCalculator calculator, double x, double y, double z,
			float power, boolean fire, Level.ExplosionInteraction interaction, ParticleOptions small, ParticleOptions large,
			WeightedList<ExplosionParticleInfo> blocks, Holder<SoundEvent> sound, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			omen.listeners.exploded((ServerLevel) (Object) this, new Vec3(x, y, z), sound);
		}
	}
}
