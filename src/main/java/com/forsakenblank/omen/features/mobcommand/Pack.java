package com.forsakenblank.omen.features.mobcommand;

import com.forsakenblank.omen.area.Area;
import com.forsakenblank.omen.area.Areas;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.features.possess.PossessService;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** The mobs that obey one player. The area goes along with the player, and mobs join when they are in it. */
public final class Pack extends Area {
	private static final int LOOK_EVERY = 10;
	/** Whoever runs after a target can go further away than where they joined. */
	private static final double KEEPS = 2;
	private static final double KEEPS_AT_LEAST = 24;
	private static final int WARDEN_LEVEL = 3;
	/** More than enough to make a Warden angry. */
	private static final int WARDEN_ANGER = 150;

	private final int most;
	private final Set<Mob> mobs = new LinkedHashSet<>();
	/** Who was hit by the owner or their team, and does not obey anymore. */
	private final Set<Mob> angry = new HashSet<>();
	/** Who the owner attacked last. */
	private @Nullable LivingEntity target;
	private int told = -1;

	Pack(Activation activation, ServerLevel level, Vec3 centre, double radius, int most) {
		super(activation, level, centre, radius, 0);
		this.most = most;
	}

	private static @Nullable Pack of(Entity mob) {
		Areas areas = mob instanceof Mob ? Areas.having(Pack.class, mob.level()) : null;

		if (areas != null) {
			for (Pack pack : areas.all(Pack.class)) {
				if (pack.mobs.contains(mob)) {
					return pack;
				}
			}
		}

		return null;
	}

	/** If a mob leaves someone alone, because it obeys them or someone in their team, or because both obey the same player. */
	public static boolean spares(@Nullable Entity mob, LivingEntity other) {
		Pack pack = mob == null ? null : of(mob);
		return pack != null && (pack.mobs.contains(other) || pack.isFriend(other));
	}

	/** A player hurt someone. Everyone who obeys that player attacks the same one. */
	public static void attacked(OmenServer omen, ServerPlayer attacker, LivingEntity victim) {
		for (Pack pack : omen.areas.all(Pack.class)) {
			if (pack.mobs.contains(victim)) {
				if (pack.isOwn(attacker.getUUID())) {
					pack.provoke((Mob) victim);
				}
			} else if (pack.ownerId().equals(attacker.getUUID()) && !pack.isFriend(victim)) {
				if (victim instanceof Mob mob) {
					// It would join otherwise, because it is near.
					pack.angry.add(mob);
				}

				pack.target = victim;
				pack.mobs.forEach(pack::send);
			}
		}
	}

	/** Its own side hit it, so it obeys nobody of them anymore. Minecraft makes it angry at whoever did that right after this. */
	private void provoke(Mob mob) {
		this.angry.add(mob);
		this.mobs.remove(mob);
		this.letGo(mob);
		this.tell();
	}

	// Who is in it

	@Override
	protected void tick(long age) {
		ServerPlayer owner = this.owner();

		if (owner == null || !owner.isAlive()) {
			return;
		}

		if (owner.level() != this.level()) {
			// Nobody comes along into another dimension.
			this.disband();
		}

		this.omen.areas.move(this, owner.level(), owner.position());

		if (age % LOOK_EVERY != 0) {
			return;
		}

		double keeps = Math.max(this.radius() * KEEPS, KEEPS_AT_LEAST);
		List.copyOf(this.mobs).forEach(mob -> {
			if (!mob.isAlive() || mob.isRemoved() || mob.level() != this.level() || !mob.closerThan(owner, keeps) || PossessService.isPossessed(mob)) {
				this.mobs.remove(mob);
				this.letGo(mob);
			}
		});

		if (this.mobs.size() < this.most) {
			this.level().getEntitiesOfClass(Mob.class, this.box(), mob -> this.contains(mob) && this.canJoin(mob)).stream()
				.sorted(Comparator.comparingDouble(mob -> mob.distanceToSqr(owner)))
				.limit(this.most - this.mobs.size())
				.toList()
				.forEach(mob -> this.join(mob, owner));
		}

		if (this.target != null && (!this.target.isAlive() || this.target.isRemoved() || this.target.level() != this.level())) {
			this.mobs.forEach(this::letGo);
			this.target = null;
		}

		// Some look for another target by themselves now and then.
		this.mobs.forEach(this::send);
		this.tell();
	}

	private boolean canJoin(Mob mob) {
		return mob instanceof Enemy && mob.isAlive() && !(mob instanceof EnderDragon) && !(mob instanceof WitherBoss)
			&& (!(mob instanceof Warden) || this.abilityLevel() >= WARDEN_LEVEL)
			&& !(mob instanceof OwnableEntity pet && pet.getRootOwner() instanceof ServerPlayer)
			&& !this.angry.contains(mob) && of(mob) == null && !PossessService.isPossessed(mob);
	}

	private void join(Mob mob, ServerPlayer owner) {
		this.mobs.add(mob);
		this.calm(mob);
		// Only the owner sees who joined.
		this.level().sendParticles(owner, ParticleTypes.WITCH, false, false, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 8, 0.2, 0.1, 0.2, 0);
	}

	/** It was after someone who it leaves alone from now on. */
	private void calm(Mob mob) {
		LivingEntity before = mob.getTarget();

		if (before != null && spares(mob, before)) {
			forget(mob, before);
		}

		LivingEntity attacker = mob.getLastHurtByMob();

		if (attacker != null && spares(mob, attacker)) {
			mob.setLastHurtByMob(null);
		}

		UUID angryAt = mob.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT) ? mob.getBrain().getMemory(MemoryModuleType.ANGRY_AT).orElse(null) : null;

		if (angryAt != null && this.isOwn(angryAt)) {
			mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
		}

		if (mob instanceof Warden warden) {
			this.level().players().stream().filter(this::isFriend).forEach(warden::clearAnger);
		}
	}

	// What they do

	private void send(Mob mob) {
		LivingEntity target = this.target;

		// Not in smoke or under a cloak, not in creative mode, and not what this kind of mob never attacks.
		if (target == null || target == mob || mob.getTarget() == target || !mob.canAttackType(target.getType()) || !mob.canAttack(target)) {
			return;
		}

		if (mob instanceof Warden warden) {
			warden.increaseAngerAt(target, WARDEN_ANGER, false);
		}

		// Newer mobs keep their target in their brain. The others have nothing there, and then this does nothing.
		mob.setTarget(target);
		mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
		mob.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
	}

	/** It does not obey anymore, and forgets who it was told to attack. */
	private void letGo(Mob mob) {
		if (this.target != null && !mob.isRemoved()) {
			forget(mob, this.target);
		}
	}

	private static void forget(Mob mob, LivingEntity target) {
		if (mob instanceof Warden warden) {
			warden.clearAnger(target);
		}

		if (mob.getLastHurtByMob() == target) {
			mob.setLastHurtByMob(null);
		}

		if (mob.getTarget() != target) {
			return;
		}

		if (mob instanceof NeutralMob neutral) {
			neutral.stopBeingAngry();
		}

		mob.setTarget(null);
		mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
	}

	private void disband() {
		List<Mob> all = List.copyOf(this.mobs);
		this.mobs.clear();
		all.forEach(this::letGo);
		this.target = null;
	}

	private void tell() {
		ServerPlayer owner = this.owner();

		if (owner != null && this.told != this.mobs.size()) {
			this.told = this.mobs.size();
			owner.displayClientMessage(Text.tr("mob_command.count", "Mobs that obey you: %s of %s", this.told, this.most), true);
		}
	}

	@Override
	protected void ended(End reason) {
		this.disband();
	}
}
