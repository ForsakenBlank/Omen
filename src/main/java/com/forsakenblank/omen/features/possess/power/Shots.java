package com.forsakenblank.omen.features.possess.power;

import com.forsakenblank.omen.features.possess.Possession;
import com.forsakenblank.omen.mixin.possess.AbstractSkeletonInvoker;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.BreezeWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/** Mobs that shoot or throw something. It is the same thing as always, but it goes where the player looks. */
final class Shots {
	/** How far ahead it is aimed. */
	static final double RANGE = 64;
	/** From here on, going straight up a bit more does not help to get further. */
	private static final double FURTHEST_ARC = 40;
	private static final float SPREAD = 1;
	private static final int BLAZE_SHOOTS = 1018;

	private Shots() {
	}

	static void arrow(Possession inside) {
		Mob mob = inside.mob();
		boolean crossbow = mob.isHolding(Items.CROSSBOW);
		ItemStack weapon = mob.getItemInHand(ProjectileUtil.getWeaponHoldingHand(mob, crossbow ? Items.CROSSBOW : Items.BOW));
		ItemStack found = mob.getProjectile(weapon);
		ItemStack ammunition = found.isEmpty() ? new ItemStack(Items.ARROW) : found;
		AbstractArrow arrow = mob instanceof AbstractSkeleton skeleton ? ((AbstractSkeletonInvoker) skeleton).omen$getArrow(ammunition, 1, weapon)
			: ProjectileUtil.getMobArrow(mob, ammunition, 1, weapon);
		mob.setAggressive(true);
		launch(inside, arrow, ammunition, 1.6F);
		sound(mob, crossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.SKELETON_SHOOT);
	}

	static void trident(Possession inside) {
		Mob mob = inside.mob();
		ItemStack trident = new ItemStack(Items.TRIDENT);
		launch(inside, new ThrownTrident(inside.level(), mob, trident), trident, 1.6F);
		sound(mob, SoundEvents.DROWNED_SHOOT);
	}

	static void snowball(Possession inside) {
		Mob mob = inside.mob();
		ItemStack snowball = new ItemStack(Items.SNOWBALL);
		launch(inside, new Snowball(inside.level(), mob, snowball), snowball, 1.6F);
		sound(mob, SoundEvents.SNOW_GOLEM_SHOOT);
	}

	static void spit(Possession inside) {
		Llama llama = (Llama) inside.mob();
		launch(inside, new LlamaSpit(inside.level(), llama), ItemStack.EMPTY, 1.5F);
		sound(llama, SoundEvents.LLAMA_SPIT);
	}

	static void windCharge(Possession inside) {
		Breeze breeze = (Breeze) inside.mob();
		launch(inside, new BreezeWindCharge(breeze, inside.level()), ItemStack.EMPTY, 0.7F);
		sound(breeze, SoundEvents.BREEZE_SHOOT);
	}

	/** Picks the potion like a witch does. */
	static void potion(Possession inside) {
		Mob witch = inside.mob();
		LivingEntity target = inside.target();
		ItemStack potion = PotionContents.createItemStack(Items.SPLASH_POTION, choose(witch, target));
		launch(inside, new ThrownSplashPotion(inside.level(), witch, potion), potion, 0.75F);
		sound(witch, SoundEvents.WITCH_THROW);
	}

	private static Holder<Potion> choose(Mob witch, LivingEntity target) {
		if (target == null) {
			return Potions.HARMING;
		}

		if (target instanceof Raider) {
			return target.getHealth() <= 4 ? Potions.HEALING : Potions.REGENERATION;
		}

		if (!target.closerThan(witch, 8) && !target.hasEffect(MobEffects.SLOWNESS)) {
			return Potions.SLOWNESS;
		}

		return target.getHealth() >= 8 && !target.hasEffect(MobEffects.POISON) ? Potions.POISON : Potions.HARMING;
	}

	static void smallFireball(Possession inside) {
		Mob mob = inside.mob();
		Vec3 from = new Vec3(mob.getX(), mob.getY(0.5) + 0.5, mob.getZ());
		SmallFireball fireball = new SmallFireball(inside.level(), mob, inside.aim(RANGE).subtract(from).normalize());
		fireball.setPos(from);
		inside.level().addFreshEntity(fireball);
		inside.level().levelEvent(null, BLAZE_SHOOTS, mob.blockPosition(), 0);
	}

	private static void sound(Mob mob, SoundEvent sound) {
		mob.playSound(sound, 1, 1 / (mob.getRandom().nextFloat() * 0.4F + 0.8F));
	}

	/** Shoots it a bit too high, so that it comes down where the player looks. */
	private static void launch(Possession inside, Projectile projectile, ItemStack item, float speed) {
		ServerLevel level = inside.level();
		Vec3 way = inside.aim(RANGE).subtract(projectile.position());
		double ticks = Math.min(way.horizontalDistance(), FURTHEST_ARC) / speed;
		double drop = projectile.getGravity() * ticks * ticks / 2;
		Projectile.spawnProjectileUsingShoot(projectile, level, item, way.x, way.y + drop, way.z, speed, SPREAD);
	}
}
