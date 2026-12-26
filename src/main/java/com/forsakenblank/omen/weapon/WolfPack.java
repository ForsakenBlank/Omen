package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.bot.brain.BrainService;
import com.forsakenblank.omen.bot.brain.Ground;
import com.forsakenblank.omen.combat.Attacks;
import com.forsakenblank.omen.null_army.NullSight;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** The wolves of one shot, from the click until the last one is gone. Decides who all of them hunt. */
final class WolfPack implements Salvo {
	private static final int ARRIVE_PER_TICK = 2;
	private static final double NEAREST = 4;
	private static final double FURTHEST = 8;
	private static final int THINK_EVERY = 5;
	private static final int GROWL_EVERY = 12;
	private static final float LOUD = 1.5F;
	/** How far from the place they were called to they look for someone. */
	private static final double SEARCHES = 24;
	/** How far away someone can be who their caller looks at, and for how long, in ticks, so that nobody is hunted by accident. */
	private static final double LOOKS_FROM = 64;
	private static final int LOOKS = 10;
	/** Whoever is further away from the prey than this comes out of smoke close to it. */
	private static final double LOST = 32;
	private static final int JUMP_EVERY = 60;
	/** How far down there can be ground below someone who flies. */
	private static final int DEEPEST = 64;

	private final int count;
	private final int stays;
	private final StrikeWolf.Build build;
	/** If they were called to a place, and look for someone there by themselves. */
	private final boolean searches;
	private @Nullable LivingEntity prey;
	private final List<StrikeWolf> wolves = new ArrayList<>();
	private final Map<StrikeWolf, Integer> jumpedAt = new HashMap<>();
	private int made;
	private int waited;
	private @Nullable LivingEntity lookedAt;
	private int looked;

	/**
	 * @param stays for how many ticks every wolf is there
	 * @param prey  who was aimed at, or null for a place
	 */
	WolfPack(int count, int stays, StrikeWolf.Build build, @Nullable LivingEntity prey) {
		this.count = count;
		this.stays = stays;
		this.build = build;
		this.searches = prey == null;
		this.prey = prey;
	}

	private static void growl(ServerLevel level, Vec3 place, float pitch) {
		level.playSound(null, place.x, place.y, place.z, SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.ANGRY).growlSound(), SoundSource.HOSTILE, LOUD, pitch);
	}

	@Override
	public void waits(Strike strike, int age) {
		if (age % GROWL_EVERY == 0) {
			Vec3 centre = this.centre(strike);
			strike.level().sendParticles(ParticleTypes.LARGE_SMOKE, centre.x, centre.y + 0.2, centre.z, 12, FURTHEST / 3, 0.1, FURTHEST / 3, 0.01);
			growl(strike.level(), centre, 0.6F + strike.random().nextFloat() * 0.2F);
		}
	}

	@Override
	public boolean fire(Strike strike, int ticks) {
		if (this.made < this.count) {
			this.arrive(strike);
		}

		this.wolves.removeIf(Entity::isRemoved);

		if (ticks % THINK_EVERY == 0) {
			this.think(strike, ticks);
		}

		return this.made >= this.count && this.wolves.isEmpty();
	}

	// Coming

	/** Around who they hunt, when that one is still there. */
	private Vec3 centre(Strike strike) {
		return this.isPrey(strike, this.prey) && strike.isReady(this.prey.getX(), this.prey.getZ()) ? this.prey.position() : strike.target();
	}

	private void arrive(Strike strike) {
		Vec3 centre = this.centre(strike);

		if (!strike.isReady(centre.x, centre.z) && ++this.waited <= Strike.PATIENCE) {
			return;
		}

		for (int i = 0; i < ARRIVE_PER_TICK && this.made < this.count && strike.hasRoom(); i++) {
			this.made++;
			Vec3 place = place(strike.level(), centre);
			StrikeWolf wolf = new StrikeWolf(strike, place == null ? strike.target() : place, this.build, this.stays);

			if (strike.add(wolf, this.stays)) {
				wolf.smoke();
				growl(strike.level(), wolf.position(), 0.8F + strike.random().nextFloat() * 0.3F);
				this.wolves.add(wolf);
			}
		}
	}

	/** Somewhere around a place, or on the ground far below it. */
	private static @Nullable Vec3 place(ServerLevel level, Vec3 centre) {
		Vec3 around = BrainService.findPlace(level, centre, NEAREST, FURTHEST);

		if (around == null) {
			// Such as in a small room.
			around = BrainService.findPlace(level, centre, 1, NEAREST);
		}

		return around == null ? Ground.find(level, centre.x, centre.y, centre.z, 2, DEEPEST, true) : around;
	}

	// Hunting

	private void think(Strike strike, int ticks) {
		if (!this.isPrey(strike, this.prey)) {
			this.prey = this.next(strike);
		}

		for (StrikeWolf wolf : this.wolves) {
			if (wolf.getTarget() != this.prey) {
				wolf.setTarget(this.prey);
			}

			if (this.prey != null) {
				this.catchUp(strike, wolf, this.prey, ticks);
			}
		}
	}

	/** If someone is there and can be hunted. Someone who hides is not, and neither is someone in creative mode. */
	private boolean isPrey(Strike strike, @Nullable LivingEntity other) {
		return other != null && other.isAlive() && !other.isRemoved() && other.level() == strike.level() && other.canBeSeenAsEnemy() && strike.mayHurt(other);
	}

	private @Nullable LivingEntity next(Strike strike) {
		LivingEntity seen = this.look(strike);

		if (seen != null || !this.searches) {
			return seen;
		}

		Vec3 centre = strike.target();
		return strike.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, SEARCHES * 2, SEARCHES * 2, SEARCHES * 2),
				other -> (other instanceof Player || other instanceof Enemy) && other.position().closerThan(centre, SEARCHES) && this.isPrey(strike, other) && !isOwn(strike, other)).stream()
			.min(Comparator.comparingDouble(other -> other.distanceToSqr(centre))).orElse(null);
	}

	/** Whoever called them, and everything that belongs to that player. */
	private static boolean isOwn(Strike strike, LivingEntity other) {
		ServerPlayer behind = Attacks.playerBehind(other);
		return behind != null && behind.getUUID().equals(strike.shooterId()) || strike.omen().decoys.isOf(other, strike.shooterId());
	}

	/** Who their caller has looked at for a while, or null. */
	private @Nullable LivingEntity look(Strike strike) {
		ServerPlayer shooter = strike.shooter();
		LivingEntity at = shooter == null || !shooter.isAlive() || shooter.level() != strike.level() ? null : NullSight.anyone(shooter, LOOKS_FROM);
		this.looked = at != null && at == this.lookedAt ? this.looked + THINK_EVERY : 0;
		this.lookedAt = at;
		return this.looked >= LOOKS && this.isPrey(strike, at) ? at : null;
	}

	private void catchUp(Strike strike, StrikeWolf wolf, LivingEntity prey, int ticks) {
		if (wolf.closerThan(prey, LOST) || ticks - this.jumpedAt.getOrDefault(wolf, -JUMP_EVERY) < JUMP_EVERY || !strike.isReady(prey.getX(), prey.getZ())) {
			return;
		}

		this.jumpedAt.put(wolf, ticks);
		Vec3 place = place(strike.level(), prey.position());

		// Someone who flies very high has no ground near them, and then it keeps running.
		if (place != null && !place.closerThan(wolf.position(), NEAREST)) {
			wolf.jumpTo(place);
		}
	}
}
