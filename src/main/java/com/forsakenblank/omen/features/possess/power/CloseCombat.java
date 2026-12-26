package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.bubble.BubbleRules;
import com.forsakenblank.omen.features.possess.Possession;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.mixin.possess.RavagerAccessor;
import com.forsakenblank.omen.moderation.FreezeService;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** What large mobs do to everyone who is close. */
final class CloseCombat {
	/** The same as after a ravager was stunned. It takes effect in the middle of it. */
	private static final int ROAR_TICKS = 20;
	/** Tells games that a golem swings its arms. */
	private static final byte SWINGS = 4;
	private static final double TOSS_REACH = 2.5;
	private static final double TOSS_SPEED = 1;
	private static final double BOOM_RANGE = 20;
	private static final float BOOM_DAMAGE = 10;

	private CloseCombat() {
	}

	/** Minecraft does the rest while the ravager ticks. */
	static void roar(Possession inside) {
		Mob ravager = inside.mob();
		((RavagerAccessor) ravager).omen$setRoarTick(ROAR_TICKS);
		ravager.playSound(SoundEvents.RAVAGER_ROAR, 1, 1);
	}

	static void toss(Possession inside) {
		Mob golem = inside.mob();
		Vec3 look = inside.look();
		Vec3 ahead = new Vec3(look.x, 0, look.z).normalize();
		inside.level().broadcastEntityEvent(golem, SWINGS);
		golem.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1, 1);

		for (Entity entity : inside.level().getEntities(golem, golem.getBoundingBox().inflate(TOSS_REACH, 1, TOSS_REACH), entity -> canToss(inside, entity))) {
			Vec3 way = entity.position().subtract(golem.position());

			if (way.dot(ahead) < 0) {
				continue;
			}

			double weight = entity instanceof LivingEntity living ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0;
			entity.push(0, TOSS_SPEED * Math.max(0, 1 - weight), 0);
			// Players only move when their own game is told to.
			entity.hurtMarked = true;
		}
	}

	private static boolean canToss(Possession inside, Entity entity) {
		return entity.isAlive() && entity.isPushable() && !IdentityService.isHidden(entity) && !FreezeService.isFrozen(entity)
			&& BubbleRules.isInside(entity) == BubbleRules.isInside(inside.mob())
			&& (!(entity instanceof LivingEntity living) || Attacks.allows(inside.user(), living));
	}

	static void boom(Possession inside) throws RefusedException {
		Mob warden = inside.mob();
		ServerLevel level = inside.level();
		LivingEntity target = inside.target();

		if (target == null || !target.closerThan(warden, BOOM_RANGE)) {
			throw new RefusedException(Text.tr("possess.no_target", "Look at someone who is close enough."));
		}

		Vec3 from = warden.position().add(warden.getAttachments().get(EntityAttachment.WARDEN_CHEST, 0, warden.getYRot()));
		Vec3 way = target.getEyePosition().subtract(from);
		Vec3 direction = way.normalize();

		for (int step = 1; step < way.length() + 7; step++) {
			Vec3 place = from.add(direction.scale(step));
			level.sendParticles(ParticleTypes.SONIC_BOOM, place.x, place.y, place.z, 1, 0, 0, 0, 0);
		}

		warden.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3, 1);

		if (target.hurtServer(level, level.damageSources().sonicBoom(warden), BOOM_DAMAGE)) {
			double weight = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			target.push(direction.x * 2.5 * weight, direction.y * 0.5 * weight, direction.z * 2.5 * weight);
			target.hurtMarked = true;
		}
	}
}
