package com.forsakenblank.omen.combat;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.Features;

import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;

/**
 * What the traits of players do to a hit, in this fixed order:
 *
 * <ol>
 * <li>{@link #raise}: Berserk makes the hit stronger.
 * <li>Minecraft works out the damage, with shields, armour and golden hearts, and takes it off.
 * <li>{@link #dealt}: Lifesteal heals the attacker with what was really taken, also when the hit kills.
 * <li>{@link #survives}: Second Wind saves the one who was hit, when nothing else does.
 * </ol>
 *
 * <p>Anything else that changes damage belongs in here too, so that the order stays the same.
 */
public final class Combat {
	private Combat() {
	}

	/** Comes after everything that can make a hit not count at all. */
	public static float raise(LivingEntity victim, DamageSource source, float damage) {
		ServerPlayer attacker = attacker(victim, source);

		if (attacker == null || damage <= 0) {
			return damage;
		}

		if (victim instanceof ServerPlayer player) {
			// Blocking with a shield is fighting too.
			withOmen(omen -> omen.homes.fought(attacker, player));
		}

		// With arrows and everything else that flies. Null members hear of hits with a weapon before.
		if (source.getDirectEntity() != attacker) {
			withOmen(omen -> omen.army.attacked(attacker, victim));
		}

		return Features.BERSERK.raise(attacker, damage);
	}

	/** @param damage the red and golden half hearts that were taken off */
	public static void dealt(LivingEntity victim, DamageSource source, float damage) {
		ServerPlayer attacker = attacker(victim, source);

		if (attacker != null && damage > 0) {
			Features.LIFESTEAL.heal(attacker, victim, damage);
		}

		if (victim instanceof ServerPlayer player && damage > 0) {
			withOmen(omen -> omen.homes.hurt(player));
		}
	}

	/** The last chance for someone without health left, after a totem did not help. */
	public static boolean survives(LivingEntity victim, DamageSource source) {
		return victim instanceof ServerPlayer player && Features.SECOND_WIND.save(player, source);
	}

	private static void withOmen(Consumer<OmenServer> action) {
		OmenServer omen = OmenServer.get();

		if (omen != null) {
			action.accept(omen);
		}
	}

	/** The player behind a hit, also from far away. Null when it was something else, or the victim themselves. */
	private static @Nullable ServerPlayer attacker(LivingEntity victim, DamageSource source) {
		return source.getEntity() instanceof ServerPlayer player && player != victim ? player : null;
	}
}
