package com.forsakenblank.omen.combat;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.mobcommand.Pack;
import com.forsakenblank.omen.features.possess.PossessService;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;

import org.jspecify.annotations.Nullable;

/**
 * Whether one player may hurt another at all. Every rule that forbids it, such as a grace period, friendly fire and arenas,
 * is asked here, before anything in {@link Combat} happens.
 */
public final class Attacks {
	private Attacks() {
	}

	/** Call this while the game starts. */
	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			// Also not by accident, such as with an arrow that was meant for someone else.
			if (Pack.spares(source.getEntity(), victim)) {
				return false;
			}

			ServerPlayer attacker = playerBehind(source.getEntity());

			if (attacker == null) {
				// Shot by a mob that a player was inside of.
				attacker = PossessService.behind(source.getDirectEntity());
			}

			Component refusal = attacker == null ? null : refusal(attacker, victim);

			if (refusal == null) {
				return true;
			}

			attacker.displayClientMessage(Text.bad(refusal), true);
			return false;
		});
	}

	/** Whose fault something is, also when a wolf, an arrow or a mob with a player inside did it. */
	public static @Nullable ServerPlayer playerBehind(@Nullable Entity entity) {
		return switch (entity) {
			case ServerPlayer player -> player;
			case Projectile projectile -> {
				ServerPlayer shooter = personally(projectile.getOwner());
				yield shooter == null ? PossessService.behind(projectile) : shooter;
			}
			case AreaEffectCloud cloud -> personally(cloud.getOwner());
			case Mob mob when PossessService.behind(mob) != null -> PossessService.behind(mob);
			case OnBehalf fighter -> fighter.fightsFor();
			case OwnableEntity pet -> pet.getRootOwner() instanceof ServerPlayer player ? player : null;
			case null, default -> null;
		};
	}

	private static @Nullable ServerPlayer personally(@Nullable Entity entity) {
		return entity instanceof ServerPlayer player ? player : PossessService.behind(entity);
	}

	/** If the rules let one player hurt someone. Does not tell them when not. */
	public static boolean allows(ServerPlayer attacker, LivingEntity victim) {
		return refusal(attacker, victim) == null;
	}

	/** Why this player cannot hurt someone, or null when they can. Test dummies and null members count as players. */
	private static @Nullable Component refusal(ServerPlayer attacker, LivingEntity victim) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen == null || victim == attacker) {
			return null;
		}

		Component orders = omen.army.refusal(attacker, victim);

		if (orders != null || !(victim instanceof ServerPlayer target)) {
			return orders;
		}

		if (omen.grace.isOn()) {
			return Text.tr("grace.no_fighting", "Grace period: players cannot hurt each other yet.");
		}

		Component arena = omen.arenas.fightRefusal(attacker, target);
		// Null members belong to the team of whoever leads them.
		return arena == null ? omen.teams.refusal(omen.army.behind(attacker), omen.army.behind(target)) : arena;
	}

	/** Poison and other bad effects of a potion that another player threw are damage too. */
	public static boolean stopsEffect(LivingEntity victim, MobEffectInstance effect, @Nullable Entity source) {
		if (source == null || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
			return false;
		}

		ServerPlayer attacker = playerBehind(source);
		return attacker != null && refusal(attacker, victim) != null;
	}
}
