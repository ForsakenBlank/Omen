package com.forsakenblank.omen.weapon;

import com.forsakenblank.omen.combat.OnBehalf;
import com.forsakenblank.omen.setting.EffectAmount;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * A wolf of a super weapon. It only hunts who its {@link WolfPack} tells it to, and never finds anyone by itself. It belongs to
 * nobody, drops nothing, and is gone when its time is over.
 */
final class StrikeWolf extends Wolf implements Explosive, OnBehalf {
	private static final double RUNS = 1.3;
	private static final float LEAPS = 0.4F;
	/** How far it looks for a way to its target. */
	private static final double FOLLOW_RANGE = 64;
	/** For how long a mob remembers which player hurt it, in ticks, like after a hit of that player. */
	private static final int REMEMBERS = 100;

	private final Strike strike;

	/**
	 * What every wolf of a pack is like.
	 *
	 * @param health in half hearts
	 * @param damage of one bite, in half hearts
	 * @param armour how much damage its armour takes, or 0 for no armour
	 */
	record Build(double health, double damage, int armour, List<EffectAmount> effects) {
	}

	/** @param stays for how many ticks it is there at most */
	StrikeWolf(Strike strike, Vec3 place, Build build, int stays) {
		super(EntityType.WOLF, strike.level());
		this.strike = strike;
		this.snapTo(place, this.random.nextFloat() * 360, 0);
		this.finalizeSpawn(strike.level(), strike.level().getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.EVENT, null);
		this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(FOLLOW_RANGE);
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(build.health);
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(build.damage);
		// Red eyes until the end, also while it has nobody to hunt.
		this.setTimeToRemainAngry(stays * 2L);

		if (build.armour > 0) {
			ItemStack armour = new ItemStack(Items.WOLF_ARMOR);
			armour.set(DataComponents.MAX_DAMAGE, build.armour);
			this.setItemSlot(EquipmentSlot.BODY, armour);
		}

		build.effects.forEach(effect -> this.addEffect(effect.create()));
		// Last, because an effect can give it more.
		this.setHealth(this.getMaxHealth());
	}

	// What it is not

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** On the other side it would be a normal wolf. */
	@Override
	public boolean canUsePortal(boolean riding) {
		return false;
	}

	@Override
	public boolean isVulnerable() {
		return true;
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
	}

	/** Bones, food, dye and shears do nothing. */
	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	// Hunting

	/** Without everything that a wolf does by itself, such as begging, following someone, and going after sheep. */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, LEAPS));
		this.goalSelector.addGoal(3, new MeleeAttackGoal(this, RUNS, true));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1));
		this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
	}

	/** Also players on Peaceful, because it is not a monster of the world. */
	@Override
	public boolean canAttack(LivingEntity other) {
		return other.canBeSeenAsEnemy() && this.strike.mayHurt(other);
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity victim) {
		ServerPlayer shooter = this.strike.shooter();

		if (!this.strike.mayHurt(victim)) {
			return false;
		}

		// A player hears who is behind it. A mob fights back against the wolf, and not against someone far away.
		Entity cause = victim instanceof Player && shooter != null ? shooter : this;
		DamageSource source = new DamageSource(level.damageSources().mobAttack(this).typeHolder(), this, cause);

		if (!(victim instanceof Player) && shooter != null && victim instanceof LivingEntity living) {
			// Before the bite, because that can kill it.
			living.setLastHurtByPlayer(shooter, REMEMBERS);
		}

		boolean hurt = victim.hurtServer(level, source, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));

		if (hurt) {
			this.setLastHurtMob(victim);
			this.playAttackSound();
		}

		return hurt;
	}

	/** It stays as angry as it was at the start. */
	@Override
	public void startPersistentAngerTimer() {
	}

	@Override
	public void stopBeingAngry() {
		this.setLastHurtByMob(null);
		this.setPersistentAngerTarget(null);
		this.setTarget(null);
	}

	@Override
	public @Nullable ServerPlayer fightsFor() {
		return this.strike.shooter();
	}

	// Coming and going

	/** Comes out of smoke, or goes into it. */
	void smoke() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.4, this.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
			level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.4, this.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
		}
	}

	/** Gets somewhere else at once. */
	void jumpTo(Vec3 place) {
		this.smoke();
		this.getNavigation().stop();
		this.teleportTo(place.x, place.y, place.z);
		this.resetFallDistance();
		this.smoke();
	}

	/** When its time is over, and when it is stopped. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason == RemovalReason.DISCARDED && !this.isRemoved()) {
			this.smoke();
		}

		super.remove(reason);
	}
}
