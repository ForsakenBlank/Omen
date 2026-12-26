package com.forsakenblank.omen.features.decoy;

import com.forsakenblank.omen.bot.Bot;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.identity.Disguise;
import com.forsakenblank.omen.identity.IdentityService;

import java.util.Comparator;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Fights the way someone who is bad at it does: swings at nothing, crouches for no reason, and hits now and then. */
final class Fighter {
	private static final double SIGHT = 12;
	private static final double REACH = 2.8;
	private static final double CLOSE = 1.8;
	private static final float MISS_CHANCE = 0.55F;
	private static final float CRIT_CHANCE = 0.2F;
	private static final float CRIT = 1.5F;
	private static final int LOOK_EVERY = 10;

	private final OmenServer omen;
	private final UUID owner;
	private final Vec3 home;
	private final float damage;
	private @Nullable LivingEntity target;
	private int nextLook;
	private int nextSwing;
	private int crouchFor;

	/** @param damage the half hearts of a normal hit */
	Fighter(OmenServer omen, UUID owner, Vec3 home, float damage) {
		this.omen = omen;
		this.owner = owner;
		this.home = home;
		this.damage = damage;
	}

	void tick(Bot bot) {
		ServerPlayer body = bot.body();

		if (--this.nextLook <= 0) {
			this.nextLook = LOOK_EVERY;
			this.target = this.findTarget(body);
		}

		LivingEntity target = this.target;

		if (target == null || !this.isEnemy(body, target)) {
			this.target = null;
			bot.walker().stroll(this.home, SIGHT / 2);
			return;
		}

		RandomSource random = body.getRandom();

		if (this.crouchFor > 0) {
			this.crouchFor--;
		} else if (random.nextInt(30) == 0) {
			this.crouchFor = 3 + random.nextInt(8);
		}

		if (body.distanceTo(target) > CLOSE && this.crouchFor == 0) {
			bot.walker().walkTo(target.position(), CLOSE, true);
		} else {
			bot.walker().stand(this.crouchFor > 0);
			bot.walker().face(target.getEyePosition());
		}

		if (--this.nextSwing <= 0 && body.distanceTo(target) <= REACH + 1) {
			this.nextSwing = 8 + random.nextInt(16);
			this.swing(body, target, random);
		}
	}

	private void swing(ServerPlayer body, LivingEntity target, RandomSource random) {
		body.swing(InteractionHand.MAIN_HAND);
		boolean hits = body.distanceTo(target) <= REACH && body.hasLineOfSight(target) && random.nextFloat() >= MISS_CHANCE;

		if (!hits || this.damage <= 0) {
			sound(body, false, false);
			return;
		}

		boolean critical = random.nextFloat() < CRIT_CHANCE;
		boolean hurt = target.hurtServer(body.level(), body.damageSources().playerAttack(body), critical ? this.damage * CRIT : this.damage);
		sound(body, hurt, critical);

		if (hurt && critical) {
			body.crit(target);
		}
	}

	private static void sound(ServerPlayer body, boolean hurt, boolean critical) {
		body.level().playSound(null, body.getX(), body.getY(), body.getZ(),
			!hurt ? SoundEvents.PLAYER_ATTACK_NODAMAGE : critical ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1, 1);
	}

	/** Whoever hit it last, and otherwise the nearest player. */
	private @Nullable LivingEntity findTarget(ServerPlayer body) {
		LivingEntity attacker = body.getLastHurtByMob();

		if (attacker != null && this.isEnemy(body, attacker)) {
			return attacker;
		}

		return body.level().players().stream()
			.filter(player -> this.isEnemy(body, player))
			.min(Comparator.comparingDouble(body::distanceToSqr))
			.orElse(null);
	}

	/** Never someone cloaked or disguised as a mob, because that would tell who they are. */
	private boolean isEnemy(ServerPlayer body, LivingEntity other) {
		if (other == body || !other.isAlive() || other.level() != body.level() || other.getUUID().equals(this.owner)
			|| body.distanceToSqr(other) > SIGHT * SIGHT || IdentityService.cloak(other) > 0 || this.omen.smoke.isBetween(body, other) || this.omen.decoys.isOf(other, this.owner)) {
			return false;
		}

		return !(other instanceof ServerPlayer player) || !player.isSpectator() && !player.isCreative() && !(IdentityService.disguise(player) instanceof Disguise.AsMob);
	}
}
